package io.github.blaublue1303.engravedrecords.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.github.blaublue1303.engravedrecords.Config;
import io.github.blaublue1303.engravedrecords.storage.TrackStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.commands.arguments.EntityArgument;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer;
import io.github.blaublue1303.engravedrecords.audio.AudioSanitizer;
import io.github.blaublue1303.engravedrecords.ModContent;
import java.util.Locale;

/**
 * Admin-Befehle fuer den Liederspeicher (Level 2):
 * <ul>
 *   <li>{@code /engravedrecords tracks [Seite]}: alle Lieder mit Groesse, Titel und wer sie hochgeladen hat</li>
 *   <li>{@code /engravedrecords give <id> [Spieler]}: neue Platte mit diesem Lied, z. B. nach Verlust</li>
 *   <li>{@code /engravedrecords delete <id>}: ein Lied loeschen (die ersten 8 Zeichen der ID reichen). Platten mit
 *   diesem Lied bleiben danach stumm.</li>
 * </ul>
 */
public final class TrackCommands {
    private static final int PAGE_SIZE = 10;
    private static final int MIN_PREFIX = 8;

    private TrackCommands() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("engravedrecords")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("tracks")
                        .executes(ctx -> list(ctx, 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(ctx -> list(ctx, IntegerArgumentType.getInteger(ctx, "page")))))
                .then(Commands.literal("give")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        TrackStorage.entries().stream().map(e -> e.id().substring(0, MIN_PREFIX)), builder))
                                .executes(ctx -> give(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> give(ctx, EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("delete")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        TrackStorage.entries().stream().map(e -> e.id().substring(0, MIN_PREFIX)), builder))
                                .executes(TrackCommands::delete))));
    }

    private static int list(CommandContext<CommandSourceStack> ctx, int page) {
        List<TrackStorage.Entry> entries = TrackStorage.entries();
        CommandSourceStack source = ctx.getSource();
        long limit = Config.MAX_STORAGE_MB.get() * 1024L * 1024L;
        source.sendSuccess(() -> Component.translatable("engravedrecords.command.summary", entries.size(),
                megabytes(TrackStorage.usedBytes()), megabytes(limit)).withStyle(ChatFormatting.GOLD), false);
        int pages = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int p = Math.min(page, pages);
        // neueste zuerst
        for (int i = entries.size() - 1 - (p - 1) * PAGE_SIZE, shown = 0; i >= 0 && shown < PAGE_SIZE; i--, shown++) {
            TrackStorage.Entry e = entries.get(i);
            String shortId = e.id().substring(0, MIN_PREFIX);
            MutableComponent id = Component.literal(shortId).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/engravedrecords delete " + shortId))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                            Component.translatable("engravedrecords.command.click_delete", e.id()))));
            source.sendSuccess(() -> Component.empty().append(id).append(Component.translatable("engravedrecords.command.entry",
                    e.title(), e.uploaderName(), megabytes(e.size())).withStyle(ChatFormatting.GRAY)), false);
        }
        if (pages > 1) {
            source.sendSuccess(() -> Component.translatable("engravedrecords.command.page", p, pages).withStyle(ChatFormatting.DARK_GRAY), false);
        }
        return entries.size();
    }

    /** Das eine Lied, dessen ID so anfaengt; sonst null und eine Fehlermeldung. */
    @Nullable
    private static TrackStorage.Entry find(CommandContext<CommandSourceStack> ctx) {
        String prefix = StringArgumentType.getString(ctx, "id").toLowerCase(Locale.ROOT);
        CommandSourceStack source = ctx.getSource();
        if (prefix.length() < MIN_PREFIX) {
            source.sendFailure(Component.translatable("engravedrecords.command.id_too_short", MIN_PREFIX));
            return null;
        }
        List<TrackStorage.Entry> matches = TrackStorage.entries().stream().filter(e -> e.id().startsWith(prefix)).toList();
        if (matches.size() != 1) {
            source.sendFailure(Component.translatable(matches.isEmpty() ? "engravedrecords.command.not_found"
                    : "engravedrecords.command.ambiguous", prefix));
            return null;
        }
        return matches.get(0);
    }

    /** Neue Platte mit einem gespeicherten Lied, z. B. wenn die letzte verloren ging. */
    private static int give(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        TrackStorage.Entry e = find(ctx);
        if (e == null) {
            return 0;
        }
        CommandSourceStack source = ctx.getSource();
        MinecraftServer server = source.getServer();
        byte[] data = TrackStorage.read(e.id());
        if (data == null) {
            source.sendFailure(Component.translatable("engravedrecords.command.not_found", e.id()));
            return 0;
        }
        // Die Laenge steht nicht im Index: Datei im Hintergrund noch einmal lesen
        CompletableFuture.supplyAsync(() -> {
            try {
                return AudioSanitizer.sanitize(data, Integer.MAX_VALUE / 1_000_000);
            } catch (OggVorbisSanitizer.InvalidAudioException ex) {
                throw new CompletionException(ex);
            }
        }).whenCompleteAsync((result, error) -> {
            if (result == null || player.hasDisconnected()) {
                source.sendFailure(Component.translatable("engravedrecords.upload.error.read"));
                return;
            }
            String title = e.title().equals("?") ? e.id().substring(0, MIN_PREFIX) : e.title();
            ItemStack stack = new ItemStack(ModContent.ENGRAVED_RECORD.get());
            stack.set(ModContent.TRACK.get(), new TrackInfo(e.id(), title, e.uploaderName(), result.durationTicks()));
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            source.sendSuccess(() -> Component.translatable("engravedrecords.command.given", title,
                    player.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
        }, server);
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        TrackStorage.Entry e = find(ctx);
        if (e == null) {
            return 0;
        }
        if (!TrackStorage.delete(e.id())) {
            source.sendFailure(Component.translatable("engravedrecords.command.not_found", e.id()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("engravedrecords.command.deleted", e.title(), megabytes(e.size()))
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static String megabytes(long bytes) {
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0);
    }
}

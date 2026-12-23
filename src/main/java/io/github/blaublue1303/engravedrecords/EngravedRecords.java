package io.github.blaublue1303.engravedrecords;

import com.mojang.logging.LogUtils;
import io.github.blaublue1303.engravedrecords.compat.automation.Automation;
import io.github.blaublue1303.engravedrecords.network.ModNetwork;
import io.github.blaublue1303.engravedrecords.server.RecordingManager;
import io.github.blaublue1303.engravedrecords.server.TrackSender;
import io.github.blaublue1303.engravedrecords.server.UploadManager;
import io.github.blaublue1303.engravedrecords.storage.TrackStorage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.util.List;

/**
 * Einstiegspunkt von Engraved Records.
 *
 * <p>Mit KI-Unterstuetzung (Claude von Anthropic) erstellt.
 *
 * <p>Ueberblick:
 * <ul>
 *   <li>{@link ModContent}: Bloecke, Items, Block-Entities, Datenkomponente</li>
 *   <li>{@code audio}: strenge Pruefung und Neuaufbau hochgeladener MP3-, OGG- und WAV-Dateien</li>
 *   <li>{@code storage}: Ablage der gepruefen Lieder im Weltordner</li>
 *   <li>{@code server}: Upload-Sitzungen und Verteilen der Lieder an die Spieler</li>
 *   <li>{@code client}: Download-Cache, Abspielen, Graveur-Bildschirm</li>
 *   <li>{@code compat.automation}: Trichter und Item-Rohre</li>
 *   <li>{@code compat.voicechat}: Mikrofon-Aufnahmen ueber Simple Voice Chat (optional)</li>
 *   <li>{@code mixin}: Anbindung an den normalen Plattenspieler</li>
 * </ul>
 */
@Mod(EngravedRecords.MOD_ID)
public final class EngravedRecords {
    public static final String MOD_ID = "engravedrecords";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EngravedRecords(IEventBus modEventBus, ModContainer container) {
        ModContent.register(modEventBus);
        modEventBus.addListener(ModNetwork::register);
        modEventBus.addListener(Automation::register);
        modEventBus.addListener(EngravedRecords::addToCreativeTabs);
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);

        if (FMLEnvironment.dist.isClient() && Boolean.getBoolean("engravedrecords.smoketest")) {
            io.github.blaublue1303.engravedrecords.client.SmokeTestClient.register();
        }

        NeoForge.EVENT_BUS.addListener(EngravedRecords::onServerStarting);
        NeoForge.EVENT_BUS.addListener(EngravedRecords::onServerStopped);
        NeoForge.EVENT_BUS.addListener(EngravedRecords::onServerTick);
        NeoForge.EVENT_BUS.addListener(EngravedRecords::onLogout);
        NeoForge.EVENT_BUS.addListener(io.github.blaublue1303.engravedrecords.server.TrackCommands::onRegisterCommands);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    /** Alle Items direkt hinter die Vanilla-Schallplatten im Tab "Werkzeuge & Hilfsmittel". */
    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) {
            return;
        }
        List<ItemStack> ours = List.of(
                new ItemStack(ModContent.BLANK_RECORD.get()),
                new ItemStack(ModContent.RECORD_ENGRAVER_ITEM.get()),
                new ItemStack(ModContent.MUSIC_BOX_ITEM.get()),
                new ItemStack(ModContent.THEME_MUSIC_BOX_ITEM.get()),
                new ItemStack(ModContent.MICROPHONE_ITEM.get()));
        ItemStack lastDisc = null;
        for (ItemStack stack : event.getParentEntries()) {
            if (stack.has(DataComponents.JUKEBOX_PLAYABLE)) {
                lastDisc = stack;
            }
        }
        boolean inSearch = lastDisc != null && event.getSearchEntries().contains(lastDisc);
        for (ItemStack stack : ours) {
            if (lastDisc == null) {
                event.accept(stack);
                continue;
            }
            event.insertAfter(lastDisc, stack, inSearch
                    ? CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS
                    : CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
            if (!inSearch) {
                event.accept(stack, CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
            }
            lastDisc = stack;
        }
    }

    private static void onServerStarting(ServerStartingEvent event) {
        TrackStorage.init(event.getServer());
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        UploadManager.clear();
        RecordingManager.clear();
        TrackSender.clear();
        TrackStorage.shutdown();
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        UploadManager.tick(event.getServer());
        RecordingManager.tick(event.getServer());
        TrackSender.tick(event.getServer());
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UploadManager.cancel(player, false);
            RecordingManager.onLogout(player);
            TrackSender.forget(player.getUUID());
        }
    }
}

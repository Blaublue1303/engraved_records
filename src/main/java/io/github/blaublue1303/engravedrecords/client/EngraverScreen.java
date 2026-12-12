package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Bildschirm des Plattengraveurs: zeigt die MP3- und OGG-Dateien aus {@code .minecraft/engraved_records/},
 * laesst einen Titel eingeben und startet das Gravieren.
 */
public class EngraverScreen extends Screen {
    private int rows = 6;
    private static final int WIDTH = 260;

    private final BlockPos pos;
    private final List<Path> files = new ArrayList<>();
    private int scroll;
    private int selected = -1;
    private String titleText = "";
    private EditBox titleBox;
    private Button engraveButton;

    public EngraverScreen(BlockPos pos) {
        super(Component.translatable("block.engravedrecords.record_engraver"));
        this.pos = pos;
        ClientUploader.acknowledge();
        reloadFiles();
    }

    public static Path musicDir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("engraved_records");
    }

    private void reloadFiles() {
        files.clear();
        Path dir = musicDir();
        try {
            Files.createDirectories(dir);
            try (Stream<Path> list = Files.list(dir)) {
                list.filter(Files::isRegularFile)
                        .filter(p -> {
                            String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                            return n.endsWith(".mp3") || n.endsWith(".ogg") || n.endsWith(".wav");
                        })
                        .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                        .forEach(files::add);
            }
        } catch (IOException e) {
            EngravedRecords.LOGGER.warn("Konnte Musikordner nicht lesen", e);
        }
        if (selected >= files.size()) {
            selected = -1;
        }
        scroll = Math.max(0, Math.min(scroll, Math.max(0, files.size() - rows)));
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    /** Hoehe ohne Liste: Titel 30, Abstand 6, Titelfeld 32, Knoepfe 26, Status 32. */
    private static final int FIXED_HEIGHT = 30 + 6 + 32 + 26 + 32;

    private int top() {
        return Math.max(4, (height - FIXED_HEIGHT - rows * 22) / 2);
    }

    @Override
    protected void init() {
        rows = Math.max(2, Math.min(8, (height - FIXED_HEIGHT - 8) / 22));
        scroll = Math.max(0, Math.min(scroll, Math.max(0, files.size() - rows)));
        int x = left();
        int y = top() + 30;
        for (int row = 0; row < rows; row++) {
            int index = scroll + row;
            if (index >= files.size()) {
                break;
            }
            Path file = files.get(index);
            String name = file.getFileName().toString();
            Component label = Component.literal(shorten(name, 34) + "  " + sizeText(file));
            if (index == selected) {
                label = label.copy().withStyle(ChatFormatting.YELLOW);
            }
            addRenderableWidget(Button.builder(label, b -> select(index)).bounds(x, y + row * 22, WIDTH - 24, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("▲"), b -> scrollBy(-1))
                .bounds(x + WIDTH - 20, y, 20, 20).build()).active = scroll > 0;
        addRenderableWidget(Button.builder(Component.literal("▼"), b -> scrollBy(1))
                .bounds(x + WIDTH - 20, y + (rows - 1) * 22, 20, 20).build()).active = scroll + rows < files.size();

        int by = y + rows * 22 + 6;
        titleBox = new EditBox(font, x, by + 12, WIDTH, 20, Component.translatable("engravedrecords.screen.title"));
        titleBox.setMaxLength(TrackInfo.MAX_TITLE_LENGTH);
        titleBox.setValue(titleText);
        titleBox.setResponder(s -> titleText = s);
        addRenderableWidget(titleBox);

        int bw = (WIDTH - 8) / 3;
        int by2 = by + 38;
        engraveButton = addRenderableWidget(Button.builder(Component.translatable("engravedrecords.screen.engrave"),
                b -> engrave()).bounds(x, by2, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("engravedrecords.screen.open_folder"),
                b -> Util.getPlatform().openFile(musicDir().toFile())).bounds(x + bw + 4, by2, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("engravedrecords.screen.refresh"), b -> {
            reloadFiles();
            rebuildWidgets();
        }).bounds(x + 2 * (bw + 4), by2, bw, 20).build());
        updateButtons();
    }

    private void select(int index) {
        selected = index;
        String name = files.get(index).getFileName().toString();
        titleText = TrackInfo.sanitizeTitle(name.substring(0, name.length() - 4).replace('_', ' '));
        rebuildWidgets();
    }

    private void scrollBy(int delta) {
        int max = Math.max(0, files.size() - rows);
        int next = Math.max(0, Math.min(max, scroll + delta));
        if (next != scroll) {
            scroll = next;
            rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollBy(scrollY > 0 ? -1 : 1);
        return true;
    }

    private void engrave() {
        if (selected < 0 || selected >= files.size() || ClientUploader.isBusy()) {
            return;
        }
        String title = TrackInfo.sanitizeTitle(titleText);
        ClientUploader.start(pos, files.get(selected), title);
    }

    private void updateButtons() {
        if (engraveButton != null) {
            engraveButton.active = selected >= 0 && !ClientUploader.isBusy()
                    && !TrackInfo.sanitizeTitle(titleText).isEmpty();
        }
    }

    @Override
    public void tick() {
        super.tick();
        updateButtons();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.distanceToSqr(pos.getCenter()) > 64 && !ClientUploader.isBusy()) {
            onClose();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        g.drawCenteredString(font, title, width / 2, y, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("engravedrecords.screen.hint").withStyle(ChatFormatting.GRAY),
                width / 2, y + 14, 0xFFFFFF);
        if (files.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("engravedrecords.screen.no_files"), width / 2, y + 50, 0xFFAA55);
            g.drawCenteredString(font, Component.literal(musicDir().toString()).withStyle(ChatFormatting.DARK_GRAY),
                    width / 2, y + 64, 0xFFFFFF);
        }
        int by = y + 30 + rows * 22 + 6;
        g.drawString(font, Component.translatable("engravedrecords.screen.title"), x, by, 0xA0A0A0);
        Component status = ClientUploader.statusLine();
        if (!status.getString().isEmpty()) {
            List<net.minecraft.util.FormattedCharSequence> lines = font.split(status, WIDTH);
            for (int i = 0; i < lines.size() && i < 3; i++) {
                g.drawCenteredString(font, lines.get(i), width / 2, by + 64 + i * 10, 0xFFFFFF);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    private static String sizeText(Path file) {
        try {
            long size = Files.size(file);
            return size >= 1024 * 1024 ? String.format(Locale.ROOT, "%.1f MB", size / 1024.0 / 1024.0)
                    : (size / 1024) + " KB";
        } catch (IOException e) {
            return "?";
        }
    }
}

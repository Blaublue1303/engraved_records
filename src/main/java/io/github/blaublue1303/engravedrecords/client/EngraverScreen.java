package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.client.ui.BrassButton;
import io.github.blaublue1303.engravedrecords.client.ui.RecordUi;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Menue des Plattengraveurs: links die Lieder aus {@code .minecraft/engraved_records/} als Plattenhuellen
 * (Suche, Scrollen, Dateien hineinziehen), rechts der Plattenteller mit Titel, Probehoeren und Gravieren.
 */
public class EngraverScreen extends Screen {
    private static final int ROW = 24;
    private static final int[] FORMAT_COLORS = {0xD6AA3C, 0x3C8CC8, 0x5EA83C};

    private record Song(Path path, String name, String format, String size) {
        int color() {
            return FORMAT_COLORS[format.equals("MP3") ? 0 : format.equals("OGG") ? 1 : 2];
        }
    }

    private final BlockPos pos;
    private final List<Song> all = new ArrayList<>();
    private final List<Song> shown = new ArrayList<>();
    private Path selected;
    private String titleText = "";
    private String search = "";
    private float scroll;
    private boolean draggingBar;

    private int x, y, w, h, listX, listY, listW, listH, deckX, deckW, discR, discY;

    private EditBox titleBox;
    private BrassButton engraveButton;
    private BrassButton listenButton;
    private RecordSoundInstance preview;
    private float angle, prevAngle, speed;
    private Component notice = Component.empty();

    public EngraverScreen(BlockPos pos) {
        super(Component.translatable("block.engravedrecords.record_engraver"));
        this.pos = pos;
        ClientUploader.acknowledge();
        reloadFiles();
    }

    public static Path musicDir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("engraved_records");
    }

    private static String format(String fileName) {
        String n = fileName.toLowerCase(Locale.ROOT);
        return n.endsWith(".mp3") ? "MP3" : n.endsWith(".ogg") ? "OGG" : n.endsWith(".wav") ? "WAV" : null;
    }

    private void reloadFiles() {
        all.clear();
        Path dir = musicDir();
        try {
            Files.createDirectories(dir);
            try (Stream<Path> list = Files.list(dir)) {
                list.filter(Files::isRegularFile)
                        .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                        .forEach(p -> {
                            String name = p.getFileName().toString();
                            if (format(name) != null) {
                                all.add(new Song(p, name, format(name), sizeText(p)));
                            }
                        });
            }
        } catch (IOException e) {
            EngravedRecords.LOGGER.warn("Konnte Musikordner nicht lesen", e);
        }
        filter();
    }

    private void filter() {
        shown.clear();
        String needle = search.toLowerCase(Locale.ROOT).strip();
        for (Song s : all) {
            if (s.name().toLowerCase(Locale.ROOT).contains(needle)) {
                shown.add(s);
            }
        }
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    private float maxScroll() {
        return Math.max(0, shown.size() * ROW - listH + 2);
    }

    // ------------------------------------------------------------------ Aufbau
    @Override
    protected void init() {
        w = Math.min(348, width - 6);
        h = Math.min(228, height - 6);
        x = (width - w) / 2;
        y = (height - h) / 2;
        deckW = Math.min(136, w * 2 / 5);
        deckX = x + w - 10 - deckW;
        listX = x + 10;
        listW = deckX - 8 - listX;
        listY = y + 38;
        listH = y + h - 34 - listY;
        // Unter der Platte: Titelfeld (20) und Knoepfe (20) plus Abstaende
        discR = Math.max(14, Math.min(deckW / 2 - 14, (h - 20 - 22 - 62) / 2));
        discY = y + 22 + discR + 2;

        EditBox searchBox = new EditBox(font, listX + 4, y + 25, listW - 8, 10, Component.translatable("engravedrecords.screen.search"));
        searchBox.setBordered(false);
        searchBox.setHint(Component.translatable("engravedrecords.screen.search").withStyle(s -> s.withColor(RecordUi.MUTED & 0xFFFFFF)));
        searchBox.setValue(search);
        searchBox.setResponder(s -> {
            search = s;
            scroll = 0;
            filter();
        });
        addRenderableWidget(searchBox);

        int by = y + h - 28;
        titleBox = new EditBox(font, deckX + 4, by - 20, deckW - 8, 10, Component.translatable("engravedrecords.screen.title"));
        titleBox.setBordered(false);
        titleBox.setMaxLength(TrackInfo.MAX_TITLE_LENGTH);
        titleBox.setHint(Component.translatable("engravedrecords.screen.title").withStyle(s -> s.withColor(RecordUi.MUTED & 0xFFFFFF)));
        titleBox.setValue(titleText);
        titleBox.setResponder(s -> titleText = s);
        addRenderableWidget(titleBox);

        listenButton = addRenderableWidget(new BrassButton(deckX, by, 24, 20, Component.literal("▶"), this::togglePreview)
                .tip(Component.translatable("engravedrecords.screen.listen")));
        engraveButton = addRenderableWidget(new BrassButton(deckX + 27, by, deckW - 27, 20,
                Component.translatable("engravedrecords.screen.engrave"), this::engrave));

        int bw = (listW - 4) / 2;
        addRenderableWidget(new BrassButton(listX, by, bw, 20, Component.translatable("engravedrecords.screen.open_folder"),
                () -> Util.getPlatform().openFile(musicDir().toFile()))
                .tip(Component.translatable("engravedrecords.screen.drop")));
        addRenderableWidget(new BrassButton(listX + bw + 4, by, listW - bw - 4, 20,
                Component.translatable("engravedrecords.screen.refresh"), this::reloadFiles));
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        updateButtons();
    }

    // ------------------------------------------------------------------ Aktionen
    /** Waehlt ein Lied aus (auch fuer den Client-Test). */
    void select(Path file) {
        for (Song s : all) {
            if (s.path().equals(file)) {
                stopPreview();
                selected = s.path();
                titleText = TrackInfo.sanitizeTitle(s.name().substring(0, s.name().length() - 4).replace('_', ' '));
                if (titleBox != null) {
                    titleBox.setValue(titleText);
                }
                updateButtons();
                return;
            }
        }
    }

    void togglePreview() {
        if (preview != null) {
            stopPreview();
        } else if (selected != null) {
            preview = RecordSoundInstance.preview(selected);
            minecraft.getSoundManager().play(preview);
        }
        updateButtons();
    }

    boolean previewPlaying() {
        return preview != null && minecraft.getSoundManager().isActive(preview);
    }

    private void stopPreview() {
        if (preview != null) {
            Minecraft.getInstance().getSoundManager().stop(preview);
            preview = null;
        }
    }

    private void engrave() {
        if (selected == null || ClientUploader.isBusy()) {
            return;
        }
        stopPreview();
        ClientUploader.start(pos, selected, TrackInfo.sanitizeTitle(titleText));
    }

    /** Dateien, die ins Fenster gezogen werden, landen im Musikordner. */
    @Override
    public void onFilesDrop(List<Path> paths) {
        Path first = null;
        int copied = 0;
        for (Path source : paths) {
            String name = source.getFileName().toString();
            if (format(name) == null || !Files.isRegularFile(source)) {
                continue;
            }
            Path target = musicDir().resolve(name);
            try {
                Files.createDirectories(musicDir());
                if (!Files.exists(target)) {
                    Files.copy(source, target);
                    copied++;
                }
                if (first == null) {
                    first = target;
                }
            } catch (IOException e) {
                EngravedRecords.LOGGER.warn("Konnte {} nicht kopieren", source, e);
            }
        }
        notice = Component.translatable("engravedrecords.screen.dropped", copied);
        search = "";
        reloadFiles();
        rebuildWidgets();
        if (first != null) {
            select(first);
        }
    }

    private void updateButtons() {
        if (engraveButton != null) {
            engraveButton.active = selected != null && !ClientUploader.isBusy()
                    && !TrackInfo.sanitizeTitle(titleText).isEmpty();
            listenButton.active = selected != null && !ClientUploader.isBusy();
            listenButton.setMessage(Component.literal(preview == null ? "▶" : "■"));
        }
    }

    // ------------------------------------------------------------------ Maus
    private boolean overList(double mx, double my) {
        return mx >= listX && mx < listX + listW && my >= listY && my < listY + listH;
    }

    private int rowAt(double mx, double my) {
        if (!overList(mx, my) || mx >= listX + listW - 6) {
            return -1;
        }
        int row = (int) ((my - listY - 1 + scroll) / ROW);
        return row >= 0 && row < shown.size() ? row : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && overList(mx, my)) {
            if (mx >= listX + listW - 6) {
                draggingBar = true;
                dragBar(my);
            } else if (rowAt(mx, my) >= 0) {
                RecordUi.click(1.5F);
                select(shown.get(rowAt(mx, my)).path());
            }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private void dragBar(double my) {
        scroll = (float) Math.max(0, Math.min(maxScroll(), (my - listY) / listH * maxScroll()));
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingBar) {
            dragBar(my);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        draggingBar = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = (float) Math.max(0, Math.min(maxScroll(), scroll - scrollY * ROW));
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        boolean busy = ClientUploader.isBusy();
        float target = busy ? 18F : preview != null ? 10F : selected != null ? 2F : 0F;
        speed += (target - speed) * 0.15F;
        prevAngle = angle;
        angle += speed;
        if (angle >= 360F) {
            angle -= 360F;
            prevAngle -= 360F;
        }
        if (preview != null && !previewPlaying() && preview.startedTicks++ > 40) {
            stopPreview();
        }
        updateButtons();
        if (minecraft.player != null && minecraft.player.distanceToSqr(pos.getCenter()) > 64 && !busy) {
            onClose();
        }
    }

    @Override
    public void removed() {
        stopPreview();
        super.removed();
    }

    // ------------------------------------------------------------------ Zeichnen
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        RecordUi.cabinet(g, x, y, w, h);
        RecordUi.title(g, font, title, width / 2, y + 9);
        RecordUi.well(g, listX, y + 22, listW, 14);
        RecordUi.well(g, listX, listY, listW, listH);
        RecordUi.well(g, deckX, y + h - 51, deckW, 16);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderList(g, mouseX, mouseY);
        renderDeck(g, partialTick);
    }

    private void renderList(GuiGraphics g, int mouseX, int mouseY) {
        g.enableScissor(listX, listY, listX + listW, listY + listH);
        int hovered = rowAt(mouseX, mouseY);
        for (int i = 0; i < shown.size(); i++) {
            int ry = listY + 1 + i * ROW - (int) scroll;
            if (ry + ROW < listY || ry > listY + listH) {
                continue;
            }
            Song s = shown.get(i);
            boolean isSelected = s.path().equals(selected);
            RecordUi.sleeve(g, listX + 2, ry + 1, listW - 10, ROW - 2, i == hovered, isSelected);
            // Die Platte schaut beim Zeigen ein Stueck aus der Huelle
            int peek = isSelected || i == hovered ? 4 : 0;
            RecordUi.vinyl(g, listX + 14 + peek, ry + ROW / 2F, 9, isSelected ? angle : 0, s.color());
            int tx = listX + 28 + peek;
            RecordUi.ink(g, font, s.name().substring(0, s.name().length() - 4), tx, ry + 4, listX + listW - 12 - tx, RecordUi.INK);
            RecordUi.ink(g, font, s.format() + " · " + s.size(), tx, ry + 13, listX + listW - 12 - tx, RecordUi.INK_SOFT);
        }
        if (shown.isEmpty()) {
            Component text = Component.translatable(all.isEmpty() ? "engravedrecords.screen.no_files" : "engravedrecords.screen.no_match");
            int ty = listY + 8;
            for (var line : font.split(text, listW - 12)) {
                g.drawCenteredString(font, line, listX + listW / 2, ty, RecordUi.CREAM);
                ty += 10;
            }
            if (all.isEmpty()) {
                for (var line : font.split(Component.translatable("engravedrecords.screen.drop"), listW - 12)) {
                    g.drawCenteredString(font, line, listX + listW / 2, ty + 6, RecordUi.MUTED);
                    ty += 10;
                }
            }
        }
        g.disableScissor();
        if (maxScroll() > 0) {
            int thumb = Math.max(14, (int) (listH * listH / (float) (shown.size() * ROW)));
            int ty = listY + (int) ((listH - thumb) * scroll / maxScroll());
            RecordUi.brass(g, listX + listW - 6, ty, 5, thumb, draggingBar, false, true);
        }
    }

    private void renderDeck(GuiGraphics g, float partialTick) {
        float cx = deckX + deckW / 2F;
        boolean busy = ClientUploader.isBusy();
        ClientUploader.State state = ClientUploader.state();
        // Teller
        RecordUi.vinyl(g, cx, discY, discR + 3, 0, 0x8A6428);
        if (selected != null) {
            int color = all.stream().filter(s -> s.path().equals(selected)).findFirst().map(Song::color).orElse(RecordUi.GOLD_LABEL);
            RecordUi.vinyl(g, cx, discY, discR, net.minecraft.util.Mth.lerp(partialTick, prevAngle, angle),
                    state == ClientUploader.State.DONE ? RecordUi.GOLD_LABEL : color);
        } else {
            g.renderItem(new ItemStack(ModContent.BLANK_RECORD.get()), (int) cx - 8, discY - 8);
        }
        float progress = state == ClientUploader.State.SENDING ? ClientUploader.progress() * 0.8F
                : state == ClientUploader.State.VALIDATING ? 0.8F + 0.15F * (float) Math.abs(Math.sin(Util.getMillis() / 300.0))
                : preview != null ? 0.15F : -1F;
        RecordUi.tonearm(g, cx, discY, discR, progress);
        if (busy) {
            int bw = deckW - 8;
            float p = state == ClientUploader.State.VALIDATING ? 1F : ClientUploader.progress();
            int top = discY + discR + 2;
            g.fill(deckX + 4, top, deckX + 4 + bw, top + 3, 0xFF1B0F07);
            g.fill(deckX + 4, top, deckX + 4 + (int) (bw * p), top + 3, RecordUi.GOLD);
        } else if (preview != null) {
            RecordUi.equalizer(g, (int) cx - 15, discY + discR - 2, 10, 9, 1F, Util.getMillis());
        }

        Component status = ClientUploader.statusLine();
        if (status.getString().isEmpty()) {
            status = notice.getString().isEmpty()
                    ? (selected == null ? Component.translatable("engravedrecords.screen.pick") : Component.empty())
                    : notice;
        }
        // Status steht zwischen Platte und Titelfeld, bei wenig Platz darueber auf der Platte
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(status, deckW - 4);
        int count = Math.min(3, lines.size());
        int ty = Math.min(discY + discR + 8, y + h - 53 - count * 10);
        if (count > 0) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 20);
            g.fill(deckX, ty - 2, deckX + deckW, ty + count * 10, 0xCC1B0F07);
            for (int i = 0; i < count; i++) {
                g.drawCenteredString(font, lines.get(i), (int) cx, ty + i * 10, RecordUi.CREAM);
            }
            g.pose().popPose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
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

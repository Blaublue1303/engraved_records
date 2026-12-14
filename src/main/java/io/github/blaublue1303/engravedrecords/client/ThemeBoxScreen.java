package io.github.blaublue1303.engravedrecords.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.block.SoundZone;
import io.github.blaublue1303.engravedrecords.block.ThemeMusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.network.OpenThemeBoxPayload;
import io.github.blaublue1303.engravedrecords.network.ThemeBoxActionPayload;
import io.github.blaublue1303.engravedrecords.network.ThemeBoxZonesPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Menue der Themen-Musikbox: zeigt die eingelegte Karte. Mit gedrueckter Maustaste ein Rechteck ziehen
 * = neuer Bereich. Bereich anklicken = auswaehlen, dann Lautstaerke einstellen oder loeschen.
 */
public class ThemeBoxScreen extends Screen {
    private static final ResourceLocation MAP_TEXTURE = EngravedRecords.id("theme_box_map");
    private static final int MAP = 128;
    private static final int PANEL = 124;
    private static final int[] ZONE_COLORS = {0x3399FF, 0xFF5533, 0x33DD55, 0xFFCC22, 0xCC44FF, 0x22DDDD, 0xFF66AA, 0xAAAAAA};

    private final BlockPos pos;
    private final int centerX;
    private final int centerZ;
    private final int scale;
    private final boolean hasMap;
    @Nullable
    private DynamicTexture texture;
    private final List<SoundZone> zones = new ArrayList<>();
    private int selected = -1;
    private int dragStartX = -1;
    private int dragStartY = -1;
    private int dragX;
    private int dragY;
    private VolumeSlider slider;
    private Button deleteButton;

    public static void open(OpenThemeBoxPayload msg) {
        Minecraft.getInstance().setScreen(new ThemeBoxScreen(msg));
    }

    private ThemeBoxScreen(OpenThemeBoxPayload msg) {
        super(Component.translatable("block.engravedrecords.theme_music_box"));
        this.pos = msg.pos();
        this.centerX = msg.centerX();
        this.centerZ = msg.centerZ();
        this.scale = msg.scale();
        this.hasMap = msg.scale() >= 0 && msg.colors().length == MAP * MAP;
        if (hasMap) {
            NativeImage image = new NativeImage(MAP, MAP, false);
            for (int y = 0; y < MAP; y++) {
                for (int x = 0; x < MAP; x++) {
                    int color = MapColor.getColorFromPackedId(msg.colors()[x + y * MAP]);
                    // leere Kartenstellen als Pergament-Farbe
                    image.setPixelRGBA(x, y, (color >>> 24) == 0 ? 0xFF8CB4D2 : color);
                }
            }
            texture = new DynamicTexture(image);
            Minecraft.getInstance().getTextureManager().register(MAP_TEXTURE, texture);
        }
        zones.addAll(msg.zones());
    }

    @Nullable
    private ThemeMusicBoxBlockEntity box() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getBlockEntity(pos) instanceof ThemeMusicBoxBlockEntity be ? be : null;
    }

    // ------------------------------------------------------------------ Koordinaten
    private int blocksPerPixel() {
        return 1 << Math.max(0, scale);
    }

    private int mapLeft() {
        return (width - MAP - 8 - PANEL) / 2;
    }

    private int mapTop() {
        return Math.max(20, (height - MAP) / 2 + 6);
    }

    private int worldX(int pixel) {
        return centerX - 64 * blocksPerPixel() + pixel * blocksPerPixel();
    }

    private int worldZ(int pixel) {
        return centerZ - 64 * blocksPerPixel() + pixel * blocksPerPixel();
    }

    private double pixelX(double worldX) {
        return (worldX - (centerX - 64 * blocksPerPixel())) / blocksPerPixel();
    }

    private double pixelZ(double worldZ) {
        return (worldZ - (centerZ - 64 * blocksPerPixel())) / blocksPerPixel();
    }

    private boolean onMap(double mx, double my) {
        return hasMap && mx >= mapLeft() && my >= mapTop() && mx < mapLeft() + MAP && my < mapTop() + MAP;
    }

    // ------------------------------------------------------------------ Aufbau
    @Override
    protected void init() {
        int px = mapLeft() + MAP + 8;
        int y = mapTop();
        addRenderableWidget(Button.builder(Component.translatable("engravedrecords.theme_box.mode"),
                b -> action(ThemeBoxActionPayload.CYCLE_MODE)).bounds(px, y, PANEL, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("engravedrecords.theme_box.eject_record"),
                b -> action(ThemeBoxActionPayload.EJECT_RECORD)).bounds(px, y + 22, PANEL, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("engravedrecords.theme_box.eject_map"),
                b -> action(ThemeBoxActionPayload.EJECT_MAP)).bounds(px, y + 44, PANEL, 20).build()).active = hasMap;
        slider = addRenderableWidget(new VolumeSlider(px, y + 74, PANEL, 20));
        deleteButton = addRenderableWidget(Button.builder(Component.translatable("engravedrecords.theme_box.delete"),
                b -> deleteSelected()).bounds(px, y + 96, PANEL, 20).build());
        updateWidgets();
    }

    private void action(int action) {
        PacketDistributor.sendToServer(new ThemeBoxActionPayload(pos, action));
    }

    private void sendZones() {
        PacketDistributor.sendToServer(new ThemeBoxZonesPayload(pos, List.copyOf(zones)));
    }

    private void deleteSelected() {
        if (selected >= 0 && selected < zones.size()) {
            zones.remove(selected);
            selected = -1;
            sendZones();
            updateWidgets();
        }
    }

    private void updateWidgets() {
        boolean has = selected >= 0 && selected < zones.size();
        slider.active = has;
        deleteButton.active = has;
        if (has) {
            slider.setVolume(zones.get(selected).volume());
        }
    }

    // ------------------------------------------------------------------ Maus
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && onMap(mx, my)) {
            int pxl = (int) (mx - mapLeft());
            int pyl = (int) (my - mapTop());
            // Bereich anklicken = auswaehlen (oberster zuerst)
            for (int i = zones.size() - 1; i >= 0; i--) {
                SoundZone z = zones.get(i);
                if (pxl >= pixelX(z.minX()) && pxl <= pixelX(z.maxX() + 1) && pyl >= pixelZ(z.minZ()) && pyl <= pixelZ(z.maxZ() + 1)) {
                    selected = i;
                    updateWidgets();
                    dragStartX = pxl;
                    dragStartY = pyl;
                    dragX = pxl;
                    dragY = pyl;
                    return true;
                }
            }
            dragStartX = pxl;
            dragStartY = pyl;
            dragX = pxl;
            dragY = pyl;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragStartX >= 0) {
            dragX = (int) Math.max(0, Math.min(MAP - 1, mx - mapLeft()));
            dragY = (int) Math.max(0, Math.min(MAP - 1, my - mapTop()));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragStartX >= 0) {
            boolean moved = Math.abs(dragX - dragStartX) >= 2 && Math.abs(dragY - dragStartY) >= 2;
            if (moved && zones.size() < SoundZone.MAX_ZONES) {
                int x1 = Math.min(dragStartX, dragX);
                int x2 = Math.max(dragStartX, dragX);
                int y1 = Math.min(dragStartY, dragY);
                int y2 = Math.max(dragStartY, dragY);
                zones.add(new SoundZone(worldX(x1), worldZ(y1), worldX(x2) + blocksPerPixel() - 1,
                        worldZ(y2) + blocksPerPixel() - 1, 100));
                selected = zones.size() - 1;
                sendZones();
                updateWidgets();
            }
            dragStartX = -1;
            dragStartY = -1;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    // ------------------------------------------------------------------ Zeichnen
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int left = mapLeft();
        int top = mapTop();
        g.drawCenteredString(font, title, width / 2, top - 16, 0xFFFFFF);

        ThemeMusicBoxBlockEntity be = box();
        int px = left + MAP + 8;
        Component status;
        if (be == null) {
            status = Component.empty();
        } else {
            TrackInfo track = be.getTrack();
            status = Component.translatable("engravedrecords.music_box.mode", be.getMode().displayName());
            Component rec = track == null ? Component.translatable("engravedrecords.theme_box.no_record")
                    : Component.literal("♪ " + track.title());
            g.drawString(font, font.plainSubstrByWidth(rec.getString(), PANEL), px, top + 122, 0xFFD27F);
        }
        List<net.minecraft.util.FormattedCharSequence> modeLines = font.split(status, PANEL);
        for (int i = 0; i < Math.min(2, modeLines.size()); i++) {
            g.drawString(font, modeLines.get(i), px, top + 134 + i * 10, 0xA0A0A0);
        }

        if (!hasMap) {
            g.fill(left, top, left + MAP, top + MAP, 0xFF3A3A3A);
            List<net.minecraft.util.FormattedCharSequence> lines =
                    font.split(Component.translatable("engravedrecords.theme_box.insert_map"), MAP - 10);
            for (int i = 0; i < lines.size(); i++) {
                g.drawCenteredString(font, lines.get(i), left + MAP / 2, top + 50 + i * 10, 0xFFFFFF);
            }
            return;
        }
        g.blit(MAP_TEXTURE, left, top, 0, 0, MAP, MAP, MAP, MAP);

        // Bereiche
        for (int i = 0; i < zones.size(); i++) {
            SoundZone z = zones.get(i);
            int x1 = left + clampPixel(pixelX(z.minX()));
            int y1 = top + clampPixel(pixelZ(z.minZ()));
            int x2 = left + clampPixel(pixelX(z.maxX() + 1));
            int y2 = top + clampPixel(pixelZ(z.maxZ() + 1));
            int rgb = ZONE_COLORS[i % ZONE_COLORS.length];
            int alpha = 0x30 + (int) (z.volume() / 100.0 * 0x60);
            g.fill(x1, y1, x2, y2, alpha << 24 | rgb);
            int outline = (i == selected ? 0xFF000000 | 0xFFFFFF : 0xC0000000 | rgb);
            g.renderOutline(x1, y1, Math.max(1, x2 - x1), Math.max(1, y2 - y1), outline);
            if (x2 - x1 > 22 && y2 - y1 > 10) {
                g.drawString(font, z.volume() + "%", x1 + 2, y1 + 2, 0xFFFFFF);
            }
        }
        // Rechteck, das gerade gezogen wird
        if (dragStartX >= 0 && (Math.abs(dragX - dragStartX) >= 2 || Math.abs(dragY - dragStartY) >= 2)) {
            int x1 = left + Math.min(dragStartX, dragX);
            int y1 = top + Math.min(dragStartY, dragY);
            g.renderOutline(x1, y1, Math.abs(dragX - dragStartX) + 1, Math.abs(dragY - dragStartY) + 1, 0xFFFFFFFF);
        }
        // Position der Box und des Spielers
        marker(g, left, top, pos.getX() + 0.5, pos.getZ() + 0.5, 0xFFFFD27F);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            marker(g, left, top, mc.player.getX(), mc.player.getZ(), 0xFFFFFFFF);
        }
        List<net.minecraft.util.FormattedCharSequence> help =
                font.split(Component.translatable("engravedrecords.theme_box.help").withStyle(ChatFormatting.GRAY), MAP);
        for (int i = 0; i < Math.min(2, help.size()); i++) {
            g.drawString(font, help.get(i), left, top + MAP + 4 + i * 10, 0xFFFFFF);
        }
    }

    private void marker(GuiGraphics g, int left, int top, double wx, double wz, int color) {
        double x = pixelX(wx);
        double z = pixelZ(wz);
        if (x < 0 || z < 0 || x >= MAP || z >= MAP) {
            return;
        }
        int ix = left + (int) x;
        int iz = top + (int) z;
        g.fill(ix - 2, iz - 2, ix + 2, iz + 2, 0xFF000000);
        g.fill(ix - 1, iz - 1, ix + 1, iz + 1, color);
    }

    private static int clampPixel(double p) {
        return (int) Math.max(0, Math.min(MAP, Math.round(p)));
    }

    @Override
    public void tick() {
        super.tick();
        Minecraft mc = Minecraft.getInstance();
        if (box() == null || (mc.player != null && mc.player.distanceToSqr(pos.getCenter()) > 64)) {
            onClose();
        }
    }

    @Override
    public void removed() {
        super.removed();
        ThemeMusicBoxBlockEntity be = box();
        if (be != null && !be.getZones().equals(zones)) {
            sendZones();
        }
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(MAP_TEXTURE);
            texture = null;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Lautstaerke des ausgewaehlten Bereichs (0-100 %). Wird beim Loslassen an den Server geschickt. */
    private class VolumeSlider extends AbstractSliderButton {
        VolumeSlider(int x, int y, int w, int h) {
            super(x, y, w, h, Component.empty(), 1.0);
            updateMessage();
        }

        void setVolume(int volume) {
            this.value = volume / 100.0;
            updateMessage();
        }

        int volume() {
            return (int) Math.round(value * 100);
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("engravedrecords.theme_box.volume", volume()));
        }

        @Override
        protected void applyValue() {
            if (selected >= 0 && selected < zones.size()) {
                zones.set(selected, zones.get(selected).withVolume(volume()));
            }
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            super.onRelease(mouseX, mouseY);
            sendZones();
        }
    }
}

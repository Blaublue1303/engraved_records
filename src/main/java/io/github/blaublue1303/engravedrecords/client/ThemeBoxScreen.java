package io.github.blaublue1303.engravedrecords.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.block.MusicBoxMode;
import io.github.blaublue1303.engravedrecords.block.SoundZone;
import io.github.blaublue1303.engravedrecords.block.ThemeMusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.client.ui.BrassButton;
import io.github.blaublue1303.engravedrecords.client.ui.BrassSlider;
import io.github.blaublue1303.engravedrecords.client.ui.RecordUi;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.network.OpenThemeBoxPayload;
import io.github.blaublue1303.engravedrecords.network.ThemeBoxActionPayload;
import io.github.blaublue1303.engravedrecords.network.ThemeBoxZonesPayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Menue der Themen-Musikbox. Auf der Karte: ziehen = neuer Bereich, ziehen im Bereich = verschieben,
 * Ecke ziehen = Groesse, Mausrad = Lautstaerke, Rechtsklick oder Entf = loeschen.
 */
public class ThemeBoxScreen extends Screen {
    private static final ResourceLocation MAP_TEXTURE = EngravedRecords.id("theme_box_map");
    private static final int MAP = 128;
    private static final int PANEL = 128;
    private static final int[] ZONE_COLORS = {0x3399FF, 0xFF5533, 0x33DD55, 0xFFCC22, 0xCC44FF, 0x22DDDD, 0xFF66AA, 0xAAAAAA};

    private enum Drag { NONE, NEW, MOVE, RESIZE }

    private final BlockPos pos;
    private final int centerX;
    private final int centerZ;
    private final int scale;
    private final boolean hasMap;
    @Nullable
    private DynamicTexture texture;
    private final List<SoundZone> zones = new ArrayList<>();
    private int selected = -1;

    private Drag drag = Drag.NONE;
    private int startX, startY, dragX, dragY;
    private SoundZone dragOrigin;
    private int anchorX, anchorZ;

    private int x, y, w, h, mapX, mapY, mapSize, panelX;
    private BrassSlider zoneSlider;
    private BrassSlider boxSlider;
    private BrassButton deleteButton;
    private float angle, prevAngle, speed;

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
            for (int py = 0; py < MAP; py++) {
                for (int px = 0; px < MAP; px++) {
                    int color = MapColor.getColorFromPackedId(msg.colors()[px + py * MAP]);
                    // leere Kartenstellen als Pergament-Farbe
                    image.setPixelRGBA(px, py, (color >>> 24) == 0 ? 0xFF8CB4D2 : color);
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

    private int worldX(int pixel) {
        return centerX - 64 * blocksPerPixel() + pixel * blocksPerPixel();
    }

    private int worldZ(int pixel) {
        return centerZ - 64 * blocksPerPixel() + pixel * blocksPerPixel();
    }

    /** Bildschirm-x einer Weltkoordinate, auf die Karte begrenzt. */
    private int screenX(double worldX) {
        double p = (worldX - (centerX - 64 * blocksPerPixel())) / blocksPerPixel();
        return mapX + (int) Math.round(Math.max(0, Math.min(MAP, p)) * mapSize / MAP);
    }

    private int screenY(double worldZ) {
        double p = (worldZ - (centerZ - 64 * blocksPerPixel())) / blocksPerPixel();
        return mapY + (int) Math.round(Math.max(0, Math.min(MAP, p)) * mapSize / MAP);
    }

    private int pixelAt(double screen, int origin) {
        return (int) Math.max(0, Math.min(MAP - 1, (screen - origin) * MAP / mapSize));
    }

    private boolean onMap(double mx, double my) {
        return hasMap && mx >= mapX && my >= mapY && mx < mapX + mapSize && my < mapY + mapSize;
    }

    private int zoneAt(double mx, double my) {
        if (!onMap(mx, my)) {
            return -1;
        }
        // der ausgewaehlte zuerst, sonst der oberste
        if (contains(selected, mx, my)) {
            return selected;
        }
        for (int i = zones.size() - 1; i >= 0; i--) {
            if (contains(i, mx, my)) {
                return i;
            }
        }
        return -1;
    }

    private boolean contains(int i, double mx, double my) {
        if (i < 0 || i >= zones.size()) {
            return false;
        }
        SoundZone z = zones.get(i);
        return mx >= screenX(z.minX()) && mx <= screenX(z.maxX() + 1) && my >= screenY(z.minZ()) && my <= screenY(z.maxZ() + 1);
    }

    // ------------------------------------------------------------------ Aufbau
    @Override
    protected void init() {
        // Karte so gross wie moeglich, in ganzen 32er-Schritten
        mapSize = Math.max(96, Math.min(192, Math.min(height - 52, width - PANEL - 34) / 32 * 32));
        w = mapSize + PANEL + 28;
        h = Math.max(mapSize + 46, Math.min(height - 4, 186));
        x = (width - w) / 2;
        y = (height - h) / 2;
        mapX = x + 10;
        mapY = y + 24;
        panelX = mapX + mapSize + 8;

        int py = y + 22;
        int third = PANEL / 3;
        for (MusicBoxMode mode : MusicBoxMode.values()) {
            ItemStack icon = new ItemStack(mode == MusicBoxMode.REDSTONE_ONCE ? Items.REDSTONE
                    : mode == MusicBoxMode.REDSTONE_LOOP ? Items.REPEATER : Items.CLOCK);
            addRenderableWidget(new BrassButton(panelX + mode.ordinal() * third, py, third - 1, 20, Component.empty(),
                    () -> action(ThemeBoxActionPayload.SET_MODE + mode.ordinal()))
                    .icon(icon).tip(mode.displayName())
                    .lit(() -> box() != null && box().getMode() == mode));
        }
        ThemeMusicBoxBlockEntity be = box();
        boxSlider = addRenderableWidget(new BrassSlider(panelX, py + 23, PANEL, 14, "engravedrecords.theme_box.box_volume",
                10, 10, be == null ? 100 : be.getVolume(), v -> { },
                v -> action(ThemeBoxActionPayload.SET_VOLUME + v)));

        zoneSlider = addRenderableWidget(new BrassSlider(panelX, y + h - 68, PANEL, 14, "engravedrecords.theme_box.volume",
                0, 5, 100, this::setSelectedVolume, v -> sendZones()));
        deleteButton = addRenderableWidget(new BrassButton(panelX, y + h - 51, PANEL, 18,
                Component.translatable("engravedrecords.theme_box.delete"), this::deleteSelected));
        int half = PANEL / 2;
        addRenderableWidget(new BrassButton(panelX, y + h - 29, half - 1, 20, Component.literal("⏏"),
                () -> action(ThemeBoxActionPayload.EJECT_RECORD))
                .icon(new ItemStack(ModContent.ENGRAVED_RECORD.get()))
                .tip(Component.translatable("engravedrecords.theme_box.eject_record")));
        addRenderableWidget(new BrassButton(panelX + half + 1, y + h - 29, half - 1, 20, Component.literal("⏏"),
                () -> action(ThemeBoxActionPayload.EJECT_MAP))
                .icon(new ItemStack(Items.FILLED_MAP))
                .tip(Component.translatable("engravedrecords.theme_box.eject_map"))).active = hasMap;
        updateWidgets();
    }

    private void action(int action) {
        PacketDistributor.sendToServer(new ThemeBoxActionPayload(pos, action));
    }

    private void sendZones() {
        PacketDistributor.sendToServer(new ThemeBoxZonesPayload(pos, List.copyOf(zones)));
    }

    private boolean hasSelection() {
        return selected >= 0 && selected < zones.size();
    }

    private void setSelectedVolume(int volume) {
        if (hasSelection()) {
            zones.set(selected, zones.get(selected).withVolume(volume));
        }
    }

    private void select(int index) {
        selected = index;
        updateWidgets();
    }

    private void deleteSelected() {
        if (hasSelection()) {
            zones.remove(selected);
            select(-1);
            sendZones();
        }
    }

    private void updateWidgets() {
        zoneSlider.active = hasSelection();
        deleteButton.active = hasSelection();
        if (hasSelection()) {
            zoneSlider.setPercent(zones.get(selected).volume());
        }
    }

    // ------------------------------------------------------------------ Maus und Tasten
    /** Obere linke Ecke des Chips fuer Bereich i. */
    private int chipX(int i) {
        return panelX + (i % 8) * 16;
    }

    private int chipY(int i) {
        return y + h - 94 + (i / 8) * 12;
    }

    private int chipAt(double mx, double my) {
        for (int i = 0; i < zones.size(); i++) {
            if (mx >= chipX(i) && mx < chipX(i) + 15 && my >= chipY(i) && my < chipY(i) + 11) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (chipAt(mx, my) >= 0) {
            RecordUi.click(1.5F);
            select(chipAt(mx, my));
            return true;
        }
        if (onMap(mx, my)) {
            int hit = zoneAt(mx, my);
            if (button == 1) {
                if (hit >= 0) {
                    RecordUi.click(0.8F);
                    select(hit);
                    deleteSelected();
                }
                return true;
            }
            if (button != 0) {
                return true;
            }
            startX = dragX = pixelAt(mx, mapX);
            startY = dragY = pixelAt(my, mapY);
            if (hit >= 0) {
                select(hit);
                SoundZone z = zones.get(hit);
                dragOrigin = z;
                boolean left = Math.abs(mx - screenX(z.minX())) <= 5;
                boolean right = Math.abs(mx - screenX(z.maxX() + 1)) <= 5;
                boolean top = Math.abs(my - screenY(z.minZ())) <= 5;
                boolean bottom = Math.abs(my - screenY(z.maxZ() + 1)) <= 5;
                if ((left || right) && (top || bottom)) {
                    drag = Drag.RESIZE;
                    anchorX = left ? z.maxX() : z.minX();
                    anchorZ = top ? z.maxZ() : z.minZ();
                } else {
                    drag = Drag.MOVE;
                }
            } else {
                select(-1);
                drag = Drag.NEW;
            }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag == Drag.NONE) {
            return super.mouseDragged(mx, my, button, dx, dy);
        }
        dragX = pixelAt(mx, mapX);
        dragY = pixelAt(my, mapY);
        int bpp = blocksPerPixel();
        if (drag == Drag.MOVE && hasSelection()) {
            int ox = (dragX - startX) * bpp;
            int oz = (dragY - startY) * bpp;
            SoundZone o = dragOrigin;
            zones.set(selected, new SoundZone(o.minX() + ox, o.minZ() + oz, o.maxX() + ox, o.maxZ() + oz, o.volume()));
        } else if (drag == Drag.RESIZE && hasSelection()) {
            int cx = worldX(dragX) + (worldX(dragX) >= anchorX ? bpp - 1 : 0);
            int cz = worldZ(dragY) + (worldZ(dragY) >= anchorZ ? bpp - 1 : 0);
            zones.set(selected, new SoundZone(anchorX, anchorZ, cx, cz, dragOrigin.volume()).normalized());
        }
        return true;
    }

    private boolean drewRect() {
        return Math.abs(dragX - startX) >= 2 && Math.abs(dragY - startY) >= 2;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag == Drag.NONE) {
            return super.mouseReleased(mx, my, button);
        }
        if (drag == Drag.NEW && drewRect() && zones.size() < SoundZone.MAX_ZONES) {
            zones.add(new SoundZone(worldX(Math.min(startX, dragX)), worldZ(Math.min(startY, dragY)),
                    worldX(Math.max(startX, dragX)) + blocksPerPixel() - 1,
                    worldZ(Math.max(startY, dragY)) + blocksPerPixel() - 1, 100));
            RecordUi.click(1.8F);
            select(zones.size() - 1);
            sendZones();
        } else if (drag != Drag.NEW && hasSelection() && !zones.get(selected).equals(dragOrigin)) {
            sendZones();
        }
        drag = Drag.NONE;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        int hit = zoneAt(mx, my);
        if (hit >= 0 && scrollY != 0) {
            select(hit);
            setSelectedVolume(Math.max(0, Math.min(100, zones.get(hit).volume() + (scrollY > 0 ? 5 : -5))));
            zoneSlider.setPercent(zones.get(hit).volume());
            RecordUi.click(1.0F + zones.get(hit).volume() / 100F);
            sendZones();
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if ((key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) && hasSelection()) {
            deleteSelected();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    // ------------------------------------------------------------------ Zeichnen
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        RecordUi.cabinet(g, x, y, w, h);
        RecordUi.title(g, font, title, width / 2, y + 10);
        RecordUi.well(g, mapX, mapY, mapSize, mapSize);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        ThemeMusicBoxBlockEntity be = box();
        renderPanel(g, be, partialTick);
        if (!hasMap) {
            g.renderItem(new ItemStack(Items.FILLED_MAP), mapX + mapSize / 2 - 8, mapY + mapSize / 2 - 30);
            int ty = mapY + mapSize / 2 - 8;
            for (var line : font.split(Component.translatable("engravedrecords.theme_box.insert_map"), mapSize - 10)) {
                g.drawCenteredString(font, line, mapX + mapSize / 2, ty, RecordUi.CREAM);
                ty += 10;
            }
            return;
        }
        renderMap(g, be, mouseX, mouseY);
    }

    private void renderPanel(GuiGraphics g, @Nullable ThemeMusicBoxBlockEntity be, float partialTick) {
        // Platte mit Titel
        int top = y + 62;
        TrackInfo track = be == null ? null : be.getTrack();
        int deckHeight = Math.min(34, y + h - 96 - top);
        if (deckHeight >= 14) {
            int r = deckHeight / 2;
            RecordUi.well(g, panelX, top, PANEL, deckHeight);
            if (track != null) {
                DyedItemColor dye = be.getRecord().get(DataComponents.DYED_COLOR);
                RecordUi.vinyl(g, panelX + r + 1, top + r, r - 1, net.minecraft.util.Mth.lerp(partialTick, prevAngle, angle),
                        dye != null ? dye.rgb() : RecordUi.GOLD_LABEL);
            }
            int tx = panelX + (track == null ? 4 : r * 2 + 4);
            String name = track == null ? Component.translatable("engravedrecords.theme_box.no_record").getString() : track.title();
            g.drawString(font, RecordUi.fit(font, name, panelX + PANEL - 3 - tx), tx, top + (deckHeight >= 22 ? 4 : r - 4), RecordUi.CREAM);
            if (deckHeight >= 22 && track != null) {
                boolean playing = be.isPlaying();
                double heard = ClientMusicBoxes.zoneVolume(be) * be.getVolume() / 100.0;
                RecordUi.equalizer(g, tx, top + deckHeight - 11, 7, 9, playing ? (float) heard : 0F, Util.getMillis());
                g.drawString(font, playing ? Math.round(heard * 100) + " %" : "❚❚", tx + 24, top + deckHeight - 10, RecordUi.MUTED);
            }
        }
        // Bereiche als farbige Chips
        for (int i = 0; i < zones.size(); i++) {
            int cx = chipX(i);
            int cy = chipY(i);
            g.fill(cx, cy, cx + 15, cy + 11, i == selected ? 0xFFFFFFFF : 0xFF1B0F07);
            g.fill(cx + 1, cy + 1, cx + 14, cy + 10, 0xFF000000 | ZONE_COLORS[i % ZONE_COLORS.length]);
            g.drawCenteredString(font, String.valueOf(i + 1), cx + 8, cy + 2, 0xFFFFFF);
        }
        if (zones.isEmpty() && hasMap) {
            int ty = chipY(0);
            for (var line : font.split(Component.translatable("engravedrecords.theme_box.draw_first"), PANEL)) {
                g.drawString(font, line, panelX, ty, RecordUi.MUTED);
                ty += 10;
            }
        }
    }

    private void renderMap(GuiGraphics g, @Nullable ThemeMusicBoxBlockEntity be, int mouseX, int mouseY) {
        g.blit(MAP_TEXTURE, mapX, mapY, mapSize, mapSize, 0, 0, MAP, MAP, MAP, MAP);
        int hovered = drag == Drag.NONE ? zoneAt(mouseX, mouseY) : -1;
        for (int i = 0; i < zones.size(); i++) {
            SoundZone z = zones.get(i);
            int x1 = screenX(z.minX());
            int y1 = screenY(z.minZ());
            int x2 = screenX(z.maxX() + 1);
            int y2 = screenY(z.maxZ() + 1);
            int rgb = ZONE_COLORS[i % ZONE_COLORS.length];
            int alpha = 0x30 + (int) (z.volume() / 100.0 * 0x60) + (i == hovered ? 0x20 : 0);
            g.fill(x1, y1, x2, y2, alpha << 24 | rgb);
            g.renderOutline(x1, y1, Math.max(1, x2 - x1), Math.max(1, y2 - y1), i == selected ? 0xFFFFFFFF : 0xE0000000 | rgb);
            if (x2 - x1 > 26 && y2 - y1 > 12) {
                g.drawString(font, z.volume() + "%", x1 + 3, y1 + 3, 0xFFFFFF);
            }
            if (i == selected) {
                for (int hx : new int[]{x1, x2}) {
                    for (int hy : new int[]{y1, y2}) {
                        g.fill(hx - 3, hy - 3, hx + 3, hy + 3, 0xFF1B0F07);
                        g.fill(hx - 2, hy - 2, hx + 2, hy + 2, 0xFFFFFFFF);
                    }
                }
            }
        }
        if (drag == Drag.NEW && drewRect()) {
            int x1 = mapX + Math.min(startX, dragX) * mapSize / MAP;
            int y1 = mapY + Math.min(startY, dragY) * mapSize / MAP;
            int x2 = mapX + (Math.max(startX, dragX) + 1) * mapSize / MAP;
            int y2 = mapY + (Math.max(startY, dragY) + 1) * mapSize / MAP;
            g.fill(x1, y1, x2, y2, 0x44FFFFFF);
            g.renderOutline(x1, y1, x2 - x1, y2 - y1, 0xFFFFFFFF);
            g.drawString(font, (Math.abs(dragX - startX) + 1) * blocksPerPixel() + " × "
                    + (Math.abs(dragY - startY) + 1) * blocksPerPixel(), x1 + 3, y1 + 3, 0xFFFFFF);
        }
        // Box (pulsiert beim Spielen) und Spieler
        float pulse = be != null && be.isPlaying() ? (Util.getMillis() % 1200) / 1200F : -1F;
        double bx = pos.getX() + 0.5;
        double bz = pos.getZ() + 0.5;
        if (pulse >= 0) {
            int r = 3 + (int) (pulse * 9);
            int color = (int) ((1 - pulse) * 255) << 24 | (RecordUi.GOLD & 0xFFFFFF);
            g.renderOutline(screenX(bx) - r, screenY(bz) - r, r * 2, r * 2, color);
        }
        marker(g, bx, bz, RecordUi.GOLD);
        if (minecraft.player != null) {
            marker(g, minecraft.player.getX(), minecraft.player.getZ(), 0xFFFFFFFF);
        }
        g.drawString(font, RecordUi.fit(font, Component.translatable("engravedrecords.theme_box.help").getString(), mapSize),
                mapX, mapY + mapSize + 5, RecordUi.MUTED);
        if (hovered >= 0) {
            SoundZone z = zones.get(hovered);
            g.renderComponentTooltip(font, List.of(
                    Component.translatable("engravedrecords.theme_box.area", hovered + 1, z.volume()),
                    Component.literal((z.maxX() - z.minX() + 1) + " × " + (z.maxZ() - z.minZ() + 1)),
                    Component.translatable("engravedrecords.theme_box.area_help").withStyle(net.minecraft.ChatFormatting.GRAY)),
                    mouseX, mouseY);
        }
    }

    private void marker(GuiGraphics g, double wx, double wz, int color) {
        int ix = screenX(wx);
        int iz = screenY(wz);
        if (ix <= mapX || iz <= mapY || ix >= mapX + mapSize || iz >= mapY + mapSize) {
            return;
        }
        g.fill(ix - 3, iz - 3, ix + 3, iz + 3, 0xFF000000);
        g.fill(ix - 2, iz - 2, ix + 2, iz + 2, color);
    }

    @Override
    public void tick() {
        super.tick();
        ThemeMusicBoxBlockEntity be = box();
        speed += ((be != null && be.isPlaying() ? 10F : 0F) - speed) * 0.1F;
        prevAngle = angle;
        angle += speed;
        if (angle >= 360F) {
            angle -= 360F;
            prevAngle -= 360F;
        }
        if (be != null && !boxSlider.isFocused()) {
            boxSlider.setPercent(be.getVolume());
        }
        if (be == null || (minecraft.player != null && minecraft.player.distanceToSqr(pos.getCenter()) > 64)) {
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

    /** Fuer den Client-Test: Mitte des Kartenbereichs auf dem Bildschirm (x, y, Groesse). */
    int[] mapBounds() {
        return new int[]{mapX, mapY, mapSize};
    }

    int zoneCount() {
        return zones.size();
    }
}

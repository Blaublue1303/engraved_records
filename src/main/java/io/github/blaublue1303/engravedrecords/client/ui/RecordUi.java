package io.github.blaublue1303.engravedrecords.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.math.Axis;
import io.github.blaublue1303.engravedrecords.EngravedRecords;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * Aussehen der Menues: Nussholz, Messing und Schallplatten, passend zu den Bloecken. Holz und Messing sind
 * die Block-Texturen der Mod, ein Resourcepack veraendert also Menues und Bloecke gemeinsam.
 */
public final class RecordUi {
    private static final ResourceLocation WOOD = EngravedRecords.id("textures/block/cabinet_wood.png");
    private static final ResourceLocation BRASS = EngravedRecords.id("textures/block/brass.png");
    private static final ResourceLocation DISC = EngravedRecords.id("ui/vinyl");
    private static final ResourceLocation LABEL = EngravedRecords.id("ui/vinyl_label");
    private static final int DISC_SIZE = 128;

    public static final int CREAM = 0xFFF3E4C0;
    public static final int MUTED = 0xFFC2A57C;
    public static final int INK = 0xFF3A2414;
    public static final int INK_SOFT = 0xFF7A5C3C;
    public static final int GOLD = 0xFFE8BC4E;
    public static final int GOLD_LABEL = 0xD6AA3C;

    private static boolean texturesReady;

    private RecordUi() {
    }

    // ------------------------------------------------------------------ Flaechen
    private static void tile(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h) {
        for (int dy = 0; dy < h; dy += 16) {
            for (int dx = 0; dx < w; dx += 16) {
                g.blit(texture, x + dx, y + dy, 0, 0, Math.min(16, w - dx), Math.min(16, h - dy), 16, 16);
            }
        }
    }

    /** Holzgehaeuse mit Messingrahmen. */
    public static void cabinet(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y + 2, x + w + 3, y + h + 4, 0x66000000);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF1B0F07);
        tile(g, BRASS, x, y, w, h);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF1B0F07);
        tile(g, WOOD, x + 4, y + 4, w - 8, h - 8);
        g.fill(x + 4, y + 4, x + w - 4, y + h - 4, 0x55000000);
        for (int cx : new int[]{x + 5, x + w - 8}) {
            for (int cy : new int[]{y + 5, y + h - 8}) {
                g.fill(cx, cy, cx + 3, cy + 3, 0xFF6E4E1E);
                g.fill(cx, cy, cx + 2, cy + 2, GOLD);
            }
        }
    }

    /** Vertiefung (dunkler Samt) mit Messingkante. */
    public static void well(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF8A6428);
        g.fill(x, y, x + w, y + h, 0xFF22140C);
        g.fill(x, y, x + w, y + 1, 0x88000000);
    }

    /** Karte wie eine Plattenhuelle. */
    public static void sleeve(GuiGraphics g, int x, int y, int w, int h, boolean hovered, boolean selected) {
        g.fill(x, y, x + w, y + h, selected ? GOLD : 0xFF4A3018);
        int paper = selected ? 0xFFFFF2CF : hovered ? 0xFFF1DFB8 : 0xFFDFC99C;
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, paper);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0x33000000);
    }

    public static void brass(GuiGraphics g, int x, int y, int w, int h, boolean hovered, boolean pressedIn, boolean enabled) {
        g.fill(x, y, x + w, y + h, 0xFF1B0F07);
        tile(g, BRASS, x + 1, y + 1, w - 2, h - 2);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, pressedIn ? 0x66000000 : 0x66FFFFFF);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, pressedIn ? 0x44FFFFFF : 0x66000000);
        if (pressedIn) {
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x55000000);
        }
        if (!enabled) {
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xAA2A1C12);
        } else if (hovered) {
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x33FFFFFF);
        }
    }

    /** Text, der bei Bedarf gekuerzt wird, ohne Schatten (fuer helle Flaechen). */
    public static void ink(GuiGraphics g, Font font, String text, int x, int y, int maxWidth, int color) {
        g.drawString(font, fit(font, text, maxWidth), x, y, color, false);
    }

    public static String fit(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - font.width("…"))) + "…";
    }

    public static void title(GuiGraphics g, Font font, Component text, int centerX, int y) {
        int w = font.width(text) + 16;
        brass(g, centerX - w / 2, y - 3, w, 14, false, false, true);
        g.drawString(font, text, centerX - font.width(text) / 2, y, INK, false);
    }

    public static void click(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.25F));
    }

    // ------------------------------------------------------------------ Schallplatte
    private static void makeTextures() {
        if (texturesReady) {
            return;
        }
        texturesReady = true;
        NativeImage disc = new NativeImage(DISC_SIZE, DISC_SIZE, true);
        NativeImage label = new NativeImage(DISC_SIZE, DISC_SIZE, true);
        double c = (DISC_SIZE - 1) / 2.0;
        for (int y = 0; y < DISC_SIZE; y++) {
            for (int x = 0; x < DISC_SIZE; x++) {
                double r = Math.hypot(x - c, y - c) / (DISC_SIZE / 2.0);
                double a = Math.atan2(y - c, x - c);
                int d = 0;
                int l = 0;
                if (r <= 1.0) {
                    int v = r > 0.95 ? 14 : (int) (r * 40) % 2 == 0 ? 40 : 24;
                    // zwei Glanzstreifen, damit man das Drehen sieht
                    double shine = Math.max(0, 1 - Math.abs(Math.abs(a + 0.8) - Math.PI / 2) / 0.35);
                    d = gray((int) (v + (r > 0.4 ? shine * 46 : 0)));
                }
                if (r < 0.36) {
                    int v = r > 0.32 ? 180 : (a > 1.1 && a < 2.0 && r > 0.14) ? 255 : 225;
                    l = gray(v);
                }
                if (r < 0.045) {
                    d = gray(190);
                    l = 0;
                }
                disc.setPixelRGBA(x, y, d);
                label.setPixelRGBA(x, y, l);
            }
        }
        Minecraft.getInstance().getTextureManager().register(DISC, new DynamicTexture(disc));
        Minecraft.getInstance().getTextureManager().register(LABEL, new DynamicTexture(label));
    }

    private static int gray(int v) {
        return 0xFF000000 | v << 16 | v << 8 | v;
    }

    /** Schallplatte um (cx, cy); {@code angle} in Grad, {@code label} = Etikettfarbe 0xRRGGBB. */
    public static void vinyl(GuiGraphics g, float cx, float cy, int radius, float angle, int label) {
        makeTextures();
        int d = radius * 2;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        g.blit(DISC, -radius, -radius, 0, 0, d, d, d, d);
        g.setColor((label >> 16 & 255) / 255F, (label >> 8 & 255) / 255F, (label & 255) / 255F, 1F);
        g.blit(LABEL, -radius, -radius, 0, 0, d, d, d, d);
        g.setColor(1F, 1F, 1F, 1F);
        g.pose().popPose();
    }

    /** Tonarm bzw. Schneidkopf; {@code progress} 0 = Rand, 1 = Etikett, kleiner 0 = abgehoben neben der Platte. */
    public static void tonearm(GuiGraphics g, float cx, float cy, int radius, float progress) {
        float pivotX = cx + radius * 0.92F;
        float pivotY = cy - radius * 0.92F;
        float angle = progress < 0 ? 4F : 20F + 24F * Math.min(1F, progress);
        int length = Math.round(radius * 1.25F);
        g.pose().pushPose();
        g.pose().translate(pivotX, pivotY, 10);
        g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        g.fill(-1, 0, 2, length, 0xFF2A2A2E);
        g.fill(-1, 0, 1, length, 0xFFC9C9D2);
        g.fill(-3, length - 3, 4, length + 5, 0xFF1B0F07);
        g.fill(-2, length - 2, 3, length + 4, GOLD);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(pivotX, pivotY, 11);
        g.fill(-4, -4, 5, 5, 0xFF1B0F07);
        g.fill(-3, -3, 4, 4, 0xFFC9A04A);
        g.fill(-1, -1, 2, 2, 0xFF2A2A2E);
        g.pose().popPose();
    }

    /** Tanzende Balken; bei {@code level} 0 flach. */
    public static void equalizer(GuiGraphics g, int x, int y, int bars, int height, float level, long millis) {
        for (int i = 0; i < bars; i++) {
            double wave = Math.abs(Math.sin(millis / (140.0 + i * 23) + i * 1.7));
            int h = Math.max(1, (int) Math.round(height * level * (0.35 + 0.65 * wave)));
            g.fill(x + i * 3, y + height - h, x + i * 3 + 2, y + height, GOLD);
        }
    }
}

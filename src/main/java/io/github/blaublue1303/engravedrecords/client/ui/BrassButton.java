package io.github.blaublue1303.engravedrecords.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;

/** Messingknopf, optional mit Item-Bild; {@code lit} haelt ihn eingedrueckt (Umschalter). */
public class BrassButton extends AbstractButton {
    private final Runnable action;
    private ItemStack icon = ItemStack.EMPTY;
    private BooleanSupplier lit = () -> false;

    public BrassButton(int x, int y, int w, int h, Component message, Runnable action) {
        super(x, y, w, h, message);
        this.action = action;
    }

    public BrassButton icon(ItemStack stack) {
        this.icon = stack;
        return this;
    }

    public BrassButton lit(BooleanSupplier supplier) {
        this.lit = supplier;
        return this;
    }

    public BrassButton tip(Component text) {
        setTooltip(Tooltip.create(text));
        return this;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    public void playDownSound(SoundManager manager) {
        RecordUi.click(1.2F);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean down = lit.getAsBoolean();
        RecordUi.brass(g, getX(), getY(), width, height, isHoveredOrFocused() && active, down, active);
        Font font = Minecraft.getInstance().font;
        int color = !active ? RecordUi.MUTED : down ? RecordUi.CREAM : RecordUi.INK;
        int iconWidth = icon.isEmpty() ? 0 : 16;
        String text = RecordUi.fit(font, getMessage().getString(), width - 6 - iconWidth);
        int textWidth = font.width(text);
        int gap = iconWidth > 0 && textWidth > 0 ? 2 : 0;
        int x = getX() + (width - iconWidth - gap - textWidth) / 2;
        if (iconWidth > 0) {
            g.renderItem(icon, x, getY() + (height - 16) / 2);
        }
        g.drawString(font, text, x + iconWidth + gap, getY() + (height - 8) / 2, color, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}

package io.github.blaublue1303.engravedrecords.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/** Schieberegler in Prozent (in Schritten), meldet waehrend des Ziehens und beim Loslassen. */
public class BrassSlider extends AbstractSliderButton {
    private final String key;
    private final int min;
    private final int step;
    private final IntConsumer onChange;
    private final IntConsumer onRelease;

    public BrassSlider(int x, int y, int w, int h, String key, int min, int step, int percent,
                       IntConsumer onChange, IntConsumer onRelease) {
        super(x, y, w, h, Component.empty(), 0);
        this.key = key;
        this.min = min;
        this.step = step;
        this.onChange = onChange;
        this.onRelease = onRelease;
        setPercent(percent);
    }

    public void setPercent(int percent) {
        value = Math.max(0, Math.min(1, (percent - min) / (double) (100 - min)));
        updateMessage();
    }

    public int percent() {
        return min + (int) Math.round(value * (100 - min) / step) * step;
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.translatable(key, percent()));
    }

    @Override
    protected void applyValue() {
        onChange.accept(percent());
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        super.onRelease(mouseX, mouseY);
        onRelease.accept(percent());
    }

    @Override
    public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        RecordUi.well(g, getX() + 1, getY() + 1, width - 2, height - 2);
        int knob = getX() + 1 + (int) (value * (width - 8));
        if (active) {
            g.fill(getX() + 2, getY() + 2, knob, getY() + height - 2, 0xFF6B4A1C);
        }
        RecordUi.brass(g, knob, getY(), 6, height, isHoveredOrFocused() && active, false, active);
        g.drawCenteredString(Minecraft.getInstance().font, getMessage(), getX() + width / 2,
                getY() + (height - 8) / 2, active ? RecordUi.CREAM : RecordUi.MUTED);
    }
}

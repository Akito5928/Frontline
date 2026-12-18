package com.frontline.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Shared look of all FL screens (MASTER_SPEC 9.2): dark background, orange accent, readable panels. */
public abstract class FlScreenBase extends Screen {
    protected static final int BG = 0xFF141414;
    protected static final int PANEL = 0xFF1D1F21;
    protected static final int TEXT = 0xFFE6E6E6;
    protected static final int SECONDARY = 0xFF9CA3AA;
    protected static final int ACCENT = 0xFFFF8C00;
    protected static final int WARNING = 0xFFFF4D4D;

    protected final Screen parent;

    protected FlScreenBase(Component title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, BG);
        g.fill(this.width - 60, 0, this.width - 56, this.height, 0x55FF8C00);
        g.fill(this.width - 48, 0, this.width - 46, this.height, 0x33FF8C00);
        g.fill(0, 56, this.width, 57, 0x55FF8C00);
        g.pose().pushPose();
        g.pose().scale(2.0F, 2.0F, 1.0F);
        g.drawString(this.font, this.title, 20, 12, ACCENT, false);
        g.pose().popPose();
        renderContent(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** Draws just the widgets (screens with their own background use this). */
    protected void renderWidgetsOnly(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
    }

    protected FlMenuButton menuButton(int x, int y, int w, Component label, Button.OnPress action) {
        return this.addRenderableWidget(new FlMenuButton(x, y, w, 22, label, action));
    }

    protected FlMenuButton menuButton(int x, int y, int w, int h, Component label, Button.OnPress action) {
        return this.addRenderableWidget(new FlMenuButton(x, y, w, h, label, action));
    }

    // ---- layout that follows the window size / GUI scale (nothing may fall off the screen)

    protected int contentTop() {
        return 70;
    }

    protected int contentBottom() {
        return this.height - 52;
    }

    protected int listX() {
        return 40;
    }

    protected int listW() {
        return Math.max(150, Math.min(250, this.width / 3));
    }

    protected int panelX() {
        return listX() + listW() + 20;
    }

    protected int panelRight() {
        return this.width - 70;
    }

    protected int panelW() {
        return Math.max(120, panelRight() - panelX());
    }

    /** Vertical distance between list entries so that `count` entries fit between the header and the footer. */
    protected int listStep(int count) {
        int avail = contentBottom() - contentTop();
        return Math.max(17, Math.min(27, avail / Math.max(1, count)));
    }

    /** BACK at the bottom left and an optional NEXT at the bottom right. */
    protected void navButtons(Component nextLabel, Runnable next) {
        menuButton(40, this.height - 40, 120, Component.translatable("screen.frontline.nav.back"), b -> back());
        if (next != null) {
            menuButton(this.width - 180, this.height - 40, 120, nextLabel, b -> next.run());
        }
    }

    protected void back() {
        this.minecraft.setScreen(parent);
    }

    protected void drawWrapped(GuiGraphics g, Component text, int x, int y, int maxWidth, int color) {
        List<FormattedCharSequence> lines = this.font.split(text, maxWidth);
        int ly = y;
        for (FormattedCharSequence line : lines) {
            g.drawString(this.font, line, x, ly, color, false);
            ly += 11;
        }
    }

    protected static String prettyWeapon(String id) {
        int i = id.indexOf(':');
        return (i >= 0 ? id.substring(i + 1) : id).toUpperCase().replace('_', ' ');
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

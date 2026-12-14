package com.frontline.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Mode select. Only Frontline is playable for now; the other two modes are shown as coming soon. */
public class ModeSelectScreen extends FlScreenBase {
    private static final int CARD_W = 210;
    private static final int GAP = 18;

    public ModeSelectScreen(Screen parent) {
        super(Component.translatable("screen.frontline.mode.title"), parent);
    }

    private int cardX(int i) {
        int total = 3 * CARD_W + 2 * GAP;
        return (this.width - total) / 2 + i * (CARD_W + GAP);
    }

    @Override
    protected void init() {
        int y = this.height / 2 + 30;
        menuButton(cardX(0) + 8, y, CARD_W - 16, Component.translatable("screen.frontline.mode.select"),
                b -> this.minecraft.setScreen(new MatchSetupScreen(this)));
        menuButton(cardX(1) + 8, y, CARD_W - 16, Component.translatable("screen.frontline.mode.soon"), b -> { }).active = false;
        menuButton(cardX(2) + 8, y, CARD_W - 16, Component.translatable("screen.frontline.mode.soon"), b -> { }).active = false;
        navButtons(null, null);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        String[] names = {"FRONTLINE", "BATTLE ROYALE", "STANDOFF"};
        String[] keys = {"frontline", "battleroyale", "standoff"};
        for (int i = 0; i < 3; i++) {
            int x = cardX(i);
            int top = this.height / 2 - 70;
            g.fill(x, top, x + CARD_W, this.height / 2 + 62, PANEL);
            g.fill(x, top, x + CARD_W, top + 3, i == 0 ? ACCENT : 0xFF3A3D40);
            g.drawString(this.font, names[i], x + 12, top + 14, i == 0 ? ACCENT : SECONDARY, false);
            drawWrapped(g, Component.translatable("screen.frontline.mode." + keys[i]), x + 12, top + 32,
                    CARD_W - 24, i == 0 ? TEXT : SECONDARY);
        }
    }
}

package com.frontline.client.screen;

import com.frontline.client.ClientState;
import com.frontline.game.StartParams;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Mode select: Frontline, Battle Royale, Standoff. */
public class ModeSelectScreen extends FlScreenBase {
    private static final int GAP = 14;
    private static final String[] NAMES = {"FRONTLINE", "BATTLE ROYALE", "STANDOFF"};

    public ModeSelectScreen(Screen parent) {
        super(Component.translatable("screen.frontline.mode.title"), parent);
    }

    private int cardW() {
        return Math.max(110, Math.min(210, (this.width - 100 - 2 * GAP) / 3));
    }

    private int cardX(int i) {
        int total = 3 * cardW() + 2 * GAP;
        return (this.width - total) / 2 + i * (cardW() + GAP);
    }

    private int cardTop() {
        return contentTop() + 6;
    }

    private int cardBottom() {
        return Math.min(contentBottom() - 8, cardTop() + 190);
    }

    @Override
    protected void init() {
        int[] modes = {StartParams.FRONTLINE, StartParams.BATTLE_ROYALE, StartParams.STANDOFF};
        for (int i = 0; i < 3; i++) {
            final int mode = modes[i];
            menuButton(cardX(i) + 8, cardBottom() - 30, cardW() - 16, Component.translatable("screen.frontline.mode.select"), b -> {
                ClientState.mode = mode;
                this.minecraft.setScreen(new MatchSetupScreen(this));
            });
        }
        navButtons(null, null);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        String[] keys = {"frontline", "battleroyale", "standoff"};
        for (int i = 0; i < 3; i++) {
            int x = cardX(i);
            boolean sel = ClientState.mode == (i == 0 ? StartParams.FRONTLINE : i == 1 ? StartParams.BATTLE_ROYALE : StartParams.STANDOFF);
            g.fill(x, cardTop(), x + cardW(), cardBottom(), PANEL);
            g.fill(x, cardTop(), x + cardW(), cardTop() + 3, sel ? ACCENT : 0xFF3A3D40);
            g.drawString(this.font, NAMES[i], x + 12, cardTop() + 12, sel ? ACCENT : TEXT, false);
            drawWrapped(g, Component.translatable("screen.frontline.mode." + keys[i]), x + 12, cardTop() + 30,
                    cardW() - 24, SECONDARY);
        }
    }
}

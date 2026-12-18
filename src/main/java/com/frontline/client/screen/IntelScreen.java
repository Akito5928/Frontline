package com.frontline.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** INTEL: how to play and the controls. */
public class IntelScreen extends FlScreenBase {
    public IntelScreen(Screen parent) {
        super(Component.translatable("screen.frontline.intel.title"), parent);
    }

    @Override
    protected void init() {
        navButtons(null, null);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        int x = 50;
        int w = this.width - 150;
        g.fill(x, contentTop() + 4, x + w, contentBottom(), PANEL);
        g.fill(x, contentTop() + 4, x + w, contentTop() + 7, ACCENT);
        int y = contentTop() + 14;
        for (int i = 1; i <= 10; i++) {
            Component line = Component.translatable("screen.frontline.intel.l" + i);
            drawWrapped(g, line, x + 14, y, w - 28, i <= 2 ? TEXT : SECONDARY);
            y += this.font.split(line, w - 28).size() * 11 + 5;
            if (y > contentBottom() - 14) {
                break;
            }
        }
    }
}

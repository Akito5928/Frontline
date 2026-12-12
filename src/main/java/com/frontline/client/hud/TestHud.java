package com.frontline.client.hud;

import com.frontline.client.ClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

public final class TestHud {
    public static final IGuiOverlay OVERLAY = TestHud::render;

    private TestHud() {}

    private static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        if (Minecraft.getInstance().options.hideGui) {
            return;
        }
        Component text = Component.translatable("hud.frontline.test", ClientState.lastPing);
        int w = gui.getFont().width(text) + 8;
        g.fill(4, 4, 4 + w, 18, 0xCC141414);
        g.fill(4, 4, 6, 18, 0xFFFF8C00);
        g.drawString(gui.getFont(), text, 10, 8, 0xFFE6E6E6, false);
    }
}

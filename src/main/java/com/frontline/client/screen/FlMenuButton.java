package com.frontline.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Flat FL-style button: dark panel, accent bar on hover. Disabled buttons are dimmed. */
public class FlMenuButton extends Button {
    public FlMenuButton(int x, int y, int w, int h, Component message, OnPress onPress) {
        super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
    }

    @Override
    public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean hover = this.active && this.isHoveredOrFocused();
        int bg = !this.active ? 0xFF181818 : (hover ? 0xFF2A2D30 : 0xFF1D1F21);
        g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
        g.fill(this.getX(), this.getY(), this.getX() + 3, this.getY() + this.height, hover ? 0xFFFF8C00 : 0xFF3A3D40);
        int color = !this.active ? 0xFF5A5F64 : (hover ? 0xFFFF8C00 : 0xFFE6E6E6);
        g.drawString(Minecraft.getInstance().font, this.getMessage(), this.getX() + 14,
                this.getY() + (this.height - 8) / 2, color, false);
    }
}

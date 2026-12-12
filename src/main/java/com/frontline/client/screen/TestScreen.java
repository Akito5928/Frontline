package com.frontline.client.screen;

import com.frontline.client.ClientState;
import com.frontline.network.FLNetwork;
import com.frontline.network.PingPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class TestScreen extends Screen {
    private static final int BG = 0xFF141414;
    private static final int PANEL = 0xFF1D1F21;
    private static final int TEXT = 0xFFE6E6E6;
    private static final int SECONDARY = 0xFF9CA3AA;
    private static final int ACCENT = 0xFFFF8C00;

    public TestScreen() {
        super(Component.translatable("screen.frontline.test.title"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;
        this.addRenderableWidget(Button.builder(Component.translatable("screen.frontline.test.ping"),
                b -> FLNetwork.CHANNEL.sendToServer(new PingPacket(System.currentTimeMillis())))
                .bounds(cx - 100, cy + 10, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.frontline.test.close"),
                b -> this.onClose())
                .bounds(cx - 100, cy + 36, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, BG);
        int cx = this.width / 2;
        int cy = this.height / 2;
        g.fill(cx - 130, cy - 70, cx + 130, cy + 70, PANEL);
        g.fill(cx - 130, cy - 70, cx + 130, cy - 67, ACCENT);
        g.drawCenteredString(this.font, this.title, cx, cy - 55, ACCENT);
        g.drawCenteredString(this.font, Component.translatable("screen.frontline.test.subtitle"), cx, cy - 40, SECONDARY);
        g.drawCenteredString(this.font,
                Component.translatable("screen.frontline.test.result", ClientState.lastPing), cx, cy - 15, TEXT);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

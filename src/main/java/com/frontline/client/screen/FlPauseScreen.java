package com.frontline.client.screen;

import com.frontline.network.FLNetwork;
import com.frontline.network.LeaveRequestPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.controls.ControlsScreen;
import net.minecraft.network.chat.Component;

/** Pause menu shown during a match instead of the vanilla one (MASTER_SPEC 9.6). */
public class FlPauseScreen extends Screen {
    public FlPauseScreen() {
        super(Component.translatable("screen.frontline.pause.title"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = this.height / 2 - 50;
        this.addRenderableWidget(Button.builder(Component.translatable("screen.frontline.pause.resume"), b -> this.onClose())
                .bounds(cx - 100, y, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.frontline.pause.settings"),
                b -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options)))
                .bounds(cx - 100, y + 24, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.frontline.pause.controls"),
                b -> this.minecraft.setScreen(new ControlsScreen(this, this.minecraft.options)))
                .bounds(cx - 100, y + 48, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.frontline.pause.leave"), b -> {
            FLNetwork.CHANNEL.sendToServer(new LeaveRequestPacket());
            this.onClose();
        }).bounds(cx - 100, y + 72, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.frontline.pause.quit"),
                b -> this.minecraft.stop())
                .bounds(cx - 100, y + 96, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xCC141414);
        int cx = this.width / 2;
        int cy = this.height / 2;
        g.fill(cx - 120, cy - 80, cx + 120, cy + 76, 0xFF1D1F21);
        g.fill(cx - 120, cy - 80, cx + 120, cy - 77, 0xFFFF8C00);
        g.drawCenteredString(this.font, this.title, cx, cy - 70, 0xFFFF8C00);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}

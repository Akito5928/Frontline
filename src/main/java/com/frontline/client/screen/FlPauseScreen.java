package com.frontline.client.screen;

import com.frontline.client.MenuActions;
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

    private Button add(int y, String key, Button.OnPress action) {
        return this.addRenderableWidget(new FlMenuButton(this.width / 2 - 110, y, 220, 22, Component.translatable(key), action));
    }

    @Override
    protected void init() {
        int y = this.height / 2 - 62;
        add(y, "screen.frontline.pause.resume", b -> this.onClose());
        add(y + 25, "screen.frontline.pause.settings", b -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options)));
        add(y + 50, "screen.frontline.pause.controls", b -> this.minecraft.setScreen(new ControlsScreen(this, this.minecraft.options)));
        add(y + 75, "screen.frontline.pause.leave", b -> {
            FLNetwork.CHANNEL.sendToServer(new LeaveRequestPacket());
            this.onClose();
        });
        add(y + 100, "screen.frontline.pause.menu", b -> {
            FLNetwork.CHANNEL.sendToServer(new LeaveRequestPacket());
            MenuActions.returnToTitle(this.minecraft);
        });
        add(y + 125, "screen.frontline.pause.quit", b -> this.minecraft.stop());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xCC141414);
        int cx = this.width / 2;
        int cy = this.height / 2;
        g.fill(cx - 124, cy - 96, cx + 124, cy + 92, 0xFF1D1F21);
        g.fill(cx - 124, cy - 96, cx + 124, cy - 93, 0xFFFF8C00);
        g.drawCenteredString(this.font, this.title, cx, cy - 84, 0xFFFF8C00);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}

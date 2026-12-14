package com.frontline.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;

/** FrontLine main menu (MASTER_SPEC 9.3). Replaces the Minecraft title screen. */
public class FlTitleScreen extends FlScreenBase {
    public FlTitleScreen() {
        super(Component.literal(""), null);
    }

    @Override
    protected void init() {
        int x = 56;
        int y = this.height / 2 - 62;
        int w = 230;
        int step = 25;
        menuButton(x, y, w, Component.translatable("menu.frontline.deploy"), b -> this.minecraft.setScreen(new ModeSelectScreen(this)));
        menuButton(x, y + step, w, Component.translatable("menu.frontline.multiplayer"), b -> this.minecraft.setScreen(new JoinMultiplayerScreen(this)));
        menuButton(x, y + step * 2, w, Component.translatable("menu.frontline.loadout"), b -> this.minecraft.setScreen(new ClassSelectScreen(this, false)));
        menuButton(x, y + step * 3, w, Component.translatable("menu.frontline.personnel"), b -> this.minecraft.setScreen(new FactionSelectScreen(this, false)));
        menuButton(x, y + step * 4, w, Component.translatable("menu.frontline.career"), b -> this.minecraft.setScreen(new CareerScreen(this)));
        menuButton(x, y + step * 5, w, Component.translatable("menu.frontline.intel"), b -> this.minecraft.setScreen(new IntelScreen(this)));
        menuButton(x, y + step * 6, w, Component.translatable("menu.frontline.settings"), b -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options)));
        menuButton(x, y + step * 7, w, Component.translatable("menu.frontline.exit"), b -> this.minecraft.stop());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, BG);
        // diagonal accent stripes on the right
        for (int i = 0; i < 14; i++) {
            int x = this.width - 330 + i * 22;
            g.fill(x, 0, x + 6, this.height, 0x14FF8C00);
        }
        g.fill(this.width - 60, 0, this.width - 56, this.height, 0x55FF8C00);
        g.fill(40, this.height / 2 - 90, 44, this.height / 2 + 125, ACCENT);
        g.pose().pushPose();
        g.pose().scale(3.0F, 3.0F, 1.0F);
        g.drawString(this.font, "FRONTLINE", 18, 10, ACCENT, false);
        g.pose().popPose();
        g.drawString(this.font, "- OPERATION ZERO -", 56, 52, TEXT, false);
        g.drawString(this.font, Component.translatable("menu.frontline.tagline"), 56, 66, SECONDARY, false);
        g.drawString(this.font, "v0.2.0  /  Minecraft 1.20.1  /  Forge  /  TACZ", 56, this.height - 22, SECONDARY, false);
        super.renderWidgetsOnly(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}

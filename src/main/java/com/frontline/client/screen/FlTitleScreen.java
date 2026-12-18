package com.frontline.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;

/** FrontLine main menu (MASTER_SPEC 9.3). Replaces the Minecraft title screen; the layout is computed from the window size. */
public class FlTitleScreen extends FlScreenBase {
    private int titleScale = 3;
    private boolean compact;

    public FlTitleScreen() {
        super(Component.literal(""), null);
    }

    @Override
    protected void init() {
        compact = this.height < 260;
        titleScale = this.height >= 300 ? 3 : 2;
        int headerH = 14 + 9 * titleScale + 18 + (compact ? 0 : 16);
        int footer = compact ? 6 : 26;
        int count = 8;
        int avail = this.height - headerH - footer - 10;
        int step = Math.max(16, Math.min(25, avail / count));
        int btnH = Math.max(14, Math.min(22, step - 2));
        int x = 56;
        int w = Math.min(230, this.width / 2 - 70);
        int y = headerH + 4;
        String[] keys = {"deploy", "multiplayer", "loadout", "personnel", "career", "intel", "settings", "exit"};
        for (int i = 0; i < count; i++) {
            final int idx = i;
            menuButton(x, y + i * step, w, btnH, Component.translatable("menu.frontline." + keys[i]), b -> open(idx));
        }
    }

    private void open(int index) {
        switch (index) {
            case 0 -> this.minecraft.setScreen(new ModeSelectScreen(this));
            case 1 -> this.minecraft.setScreen(new JoinMultiplayerScreen(this));
            case 2 -> this.minecraft.setScreen(new ClassSelectScreen(this, false));
            case 3 -> this.minecraft.setScreen(new FactionSelectScreen(this, false));
            case 4 -> this.minecraft.setScreen(new CareerScreen(this));
            case 5 -> this.minecraft.setScreen(new IntelScreen(this));
            case 6 -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options));
            default -> this.minecraft.stop();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, BG);
        for (int i = 0; i < 14; i++) {                           // diagonal-looking accent stripes on the right
            int x = this.width - 330 + i * 22;
            g.fill(x, 0, x + 6, this.height, 0x14FF8C00);
        }
        g.fill(this.width - 60, 0, this.width - 56, this.height, 0x55FF8C00);
        g.fill(40, 12, 44, this.height - 12, ACCENT);
        g.pose().pushPose();
        g.pose().scale((float) titleScale, (float) titleScale, 1.0F);
        g.drawString(this.font, "FRONTLINE", 56 / titleScale, 12 / titleScale + 1, ACCENT, false);
        g.pose().popPose();
        int y = 14 + 9 * titleScale + 4;
        g.drawString(this.font, "- OPERATION ZERO -", 56, y, TEXT, false);
        if (!compact) {
            g.drawString(this.font, Component.translatable("menu.frontline.tagline"), 56, y + 12, SECONDARY, false);
            g.drawString(this.font, "v0.3.0  /  Minecraft 1.20.1  /  Forge  /  TACZ", 56, this.height - 18, SECONDARY, false);
        }
        super.renderWidgetsOnly(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}

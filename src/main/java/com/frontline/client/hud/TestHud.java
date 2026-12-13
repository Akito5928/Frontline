package com.frontline.client.hud;

import com.frontline.client.ClientState;
import com.frontline.network.HudPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** Frontline HUD: tickets, timer, objective progress, respawn timer, K/D. Colors follow MASTER_SPEC 9.2. */
public final class TestHud {
    public static final IGuiOverlay OVERLAY = TestHud::render;

    private static final int PANEL = 0xCC1D1F21;
    private static final int TEXT = 0xFFE6E6E6;
    private static final int SECONDARY = 0xFF9CA3AA;
    private static final int ACCENT = 0xFFFF8C00;
    private static final int WARNING = 0xFFFF4D4D;

    private TestHud() {}

    private static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) {
            return;
        }
        HudPacket h = ClientState.hud;
        if (h == null || h.state() < 3) { // IDLE, SETUP, WAITING: nothing to show
            return;
        }
        int cx = width / 2;
        int totalSec = Math.max(0, h.remainingTicks() / 20);
        String time = String.format("%02d:%02d", totalSec / 60, totalSec % 60);
        Component line = Component.translatable("hud.frontline.status", h.tickets(), time);
        int w = 190;
        g.fill(cx - w / 2, 4, cx + w / 2, 40, PANEL);
        g.fill(cx - w / 2, 4, cx + w / 2, 6, ACCENT);
        g.drawCenteredString(gui.getFont(), line, cx, 10, TEXT);

        if (h.activeIndex() < h.objectiveCount()) {
            String name = String.valueOf((char) ('A' + h.activeIndex()));
            g.drawCenteredString(gui.getFont(),
                    Component.translatable("hud.frontline.objective", name, h.progressPercent()), cx, 22, SECONDARY);
            int barW = w - 20;
            g.fill(cx - barW / 2, 33, cx + barW / 2, 36, 0xFF141414);
            g.fill(cx - barW / 2, 33, cx - barW / 2 + barW * h.progressPercent() / 100, 36, ACCENT);
        }

        g.drawString(gui.getFont(), Component.translatable("hud.frontline.kd", h.kills(), h.deaths()),
                8, height - 16, TEXT, true);

        if (h.state() == 3) {
            g.drawCenteredString(gui.getFont(), Component.translatable("hud.frontline.briefing"), cx, height / 2 - 40, ACCENT);
        }
        if (h.respawnTicks() > 0) {
            g.drawCenteredString(gui.getFont(),
                    Component.translatable("hud.frontline.respawn", (h.respawnTicks() + 19) / 20), cx, height / 2 - 20, WARNING);
        }
    }
}

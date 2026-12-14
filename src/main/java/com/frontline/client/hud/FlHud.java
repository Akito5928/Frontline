package com.frontline.client.hud;

import com.frontline.client.ClientState;
import com.frontline.network.HudPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.List;

/** Frontline HUD. Colors follow MASTER_SPEC 9.2. */
public final class FlHud {
    public static final IGuiOverlay OVERLAY = FlHud::render;

    private static final int PANEL = 0xCC1D1F21;
    private static final int BG = 0xFF141414;
    private static final int TEXT = 0xFFE6E6E6;
    private static final int SECONDARY = 0xFF9CA3AA;
    private static final int ACCENT = 0xFFFF8C00;
    private static final int WARNING = 0xFFFF4D4D;
    private static final int BLUE = 0xFF2F6FDE;
    private static final int ARMOR = 0xFF5BA3E0;

    private FlHud() {}

    private static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        HudPacket p = ClientState.hud;
        if (mc.options.hideGui || p == null || p.state() < 3) {
            return;
        }
        Font font = gui.getFont();
        topPanel(g, font, p, width);
        bottomBars(g, font, p, width, height);
        squad(g, font, p);
        killFeed(g, font, p, width);
        hitMarker(g, width, height);
        centerMessages(g, font, p, width, height);
    }

    private static void topPanel(GuiGraphics g, Font font, HudPacket p, int width) {
        int cx = width / 2;
        int totalSec = Math.max(0, p.remainingTicks() / 20);
        String time = String.format("%02d:%02d", totalSec / 60, totalSec % 60);
        int w = 300;
        g.fill(cx - w / 2, 4, cx + w / 2, 66, PANEL);
        g.fill(cx - w / 2, 4, cx + w / 2, 6, ACCENT);
        g.drawString(font, p.attackerName(), cx - w / 2 + 8, 9, p.attackerColor(), false);
        String dn = p.defenderName();
        g.drawString(font, dn, cx + w / 2 - 8 - font.width(dn), 9, p.defenderColor(), false);
        g.drawCenteredString(font, Component.translatable("hud.frontline.status", p.tickets(), time), cx, 21, TEXT);
        if (p.sector() < p.sectorCount()) {
            g.drawCenteredString(font, Component.translatable("hud.frontline.sector", p.sector() + 1, p.sectorCount()),
                    cx, 32, SECONDARY);
        }
        List<HudPacket.ObjectiveStatus> objs = p.objectives();
        int n = objs.size();
        for (int i = 0; i < n; i++) {
            HudPacket.ObjectiveStatus o = objs.get(i);
            int slotW = (w - 20) / Math.max(1, n);
            int x0 = cx - w / 2 + 10 + i * slotW;
            g.drawString(font, Component.translatable("hud.frontline.objective", o.id(), o.percent()), x0, 43, TEXT, false);
            g.fill(x0, 54, x0 + slotW - 6, 58, BG);
            g.fill(x0, 54, x0 + (slotW - 6) * Math.max(0, Math.min(100, o.percent())) / 100, 58, ACCENT);
        }
    }

    private static void bottomBars(GuiGraphics g, Font font, HudPacket p, int width, int height) {
        int cx = width / 2;
        int w = 180;
        int x = cx - w / 2;
        int hpY = height - 34;
        int hp = Math.max(0, Math.min(100, p.hp()));
        g.fill(x - 1, hpY - 1, x + w + 1, hpY + 9, BG);
        g.fill(x, hpY, x + w * hp / 100, hpY + 8, hp > 30 ? ACCENT : WARNING);
        g.drawString(font, Component.translatable("hud.frontline.hp", hp), x, hpY - 11, TEXT, true);
        int armor = Math.max(0, Math.min(100, p.armor()));
        g.fill(x - 1, hpY + 11, x + w + 1, hpY + 17, BG);
        g.fill(x, hpY + 12, x + w * armor / 100, hpY + 16, ARMOR);
        g.drawString(font, Component.translatable("hud.frontline.armor", armor), x + 70, hpY - 11, SECONDARY, true);
        g.drawString(font, Component.translatable("hud.frontline.kda", p.kills(), p.deaths(), p.assists(), p.score()),
                8, height - 16, TEXT, true);
    }

    private static void squad(GuiGraphics g, Font font, HudPacket p) {
        int y = 76;
        for (HudPacket.SquadEntry s : p.squad()) {
            int color = s.life() == 1 ? WARNING : (s.life() >= 2 ? SECONDARY : TEXT);
            String tag = s.leader() ? "* " : "";
            String state = s.life() == 1 ? " DOWN" : (s.life() >= 2 ? " --" : "");
            g.fill(6, y - 2, 130, y + 16, PANEL);
            g.drawString(font, tag + s.name() + state, 10, y, color, false);
            int hp = s.life() >= 2 ? 0 : Math.max(0, Math.min(100, s.hpPercent()));
            g.fill(10, y + 10, 124, y + 13, BG);
            g.fill(10, y + 10, 10 + 114 * hp / 100, y + 13, hp > 30 ? ACCENT : WARNING);
            y += 22;
        }
    }

    private static void killFeed(GuiGraphics g, Font font, HudPacket p, int width) {
        long now = System.currentTimeMillis();
        int y = 8;
        for (ClientState.FeedEntry e : ClientState.KILL_FEED) {
            if (now - e.timeMs() > 6000L) {
                continue;
            }
            String left = e.killer().isEmpty() ? "" : e.killer() + "  >  ";
            int total = font.width(left) + font.width(e.victim());
            int x = width - 8 - total;
            g.fill(x - 3, y - 2, width - 5, y + 10, PANEL);
            if (!left.isEmpty()) {
                g.drawString(font, e.killer(), x, y, e.killerTeam() == 0 ? p.attackerColor() : p.defenderColor(), false);
                g.drawString(font, "  >  ", x + font.width(e.killer()), y, SECONDARY, false);
            }
            g.drawString(font, e.victim(), x + font.width(left), y, e.victimTeam() == 0 ? p.attackerColor() : p.defenderColor(), false);
            y += 14;
        }
    }

    private static void hitMarker(GuiGraphics g, int width, int height) {
        if (System.currentTimeMillis() > ClientState.hitMarkerUntilMs) {
            return;
        }
        int cx = width / 2;
        int cy = height / 2;
        int color = ClientState.hitMarkerKill ? WARNING : TEXT;
        for (int i = 4; i <= 8; i += 2) {
            g.fill(cx - i - 1, cy - i - 1, cx - i + 1, cy - i + 1, color);
            g.fill(cx + i - 1, cy - i - 1, cx + i + 1, cy - i + 1, color);
            g.fill(cx - i - 1, cy + i - 1, cx - i + 1, cy + i + 1, color);
            g.fill(cx + i - 1, cy + i - 1, cx + i + 1, cy + i + 1, color);
        }
    }

    private static void centerMessages(GuiGraphics g, Font font, HudPacket p, int width, int height) {
        int cx = width / 2;
        if (p.state() == 3) {
            g.drawCenteredString(font, Component.translatable("hud.frontline.briefing"), cx, height / 2 - 40, ACCENT);
        }
        if (p.life() == 1) {
            g.drawCenteredString(font, Component.translatable("hud.frontline.down", (p.downTicks() + 19) / 20),
                    cx, height / 2 - 30, WARNING);
            if (p.reviveTicks() > 0) {
                g.drawCenteredString(font, Component.translatable("hud.frontline.revive", p.reviveTicks() * 100 / 80),
                        cx, height / 2 - 18, ACCENT);
            }
        } else if (p.respawnTicks() > 0) {
            g.drawCenteredString(font, Component.translatable("hud.frontline.respawn", (p.respawnTicks() + 19) / 20),
                    cx, height / 2 - 20, WARNING);
        }
    }
}

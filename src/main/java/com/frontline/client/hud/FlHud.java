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

/** FL HUD for every mode: info panel, objectives, HP/armor, squad, kill feed, hit marker, minimap. Colors follow MASTER_SPEC 9.2. */
public final class FlHud {
    public static final IGuiOverlay OVERLAY = FlHud::render;

    private static final int PANEL = 0xCC1D1F21;
    private static final int BG = 0xFF141414;
    private static final int TEXT = 0xFFE6E6E6;
    private static final int SECONDARY = 0xFF9CA3AA;
    private static final int ACCENT = 0xFFFF8C00;
    private static final int WARNING = 0xFFFF4D4D;
    private static final int ARMOR = 0xFF5BA3E0;
    private static final float MAP_RANGE = 70.0F;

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
        squad(g, font, p, width);
        killFeed(g, font, p, width);
        hitMarker(g, width, height);
        centerMessages(g, font, p, width, height);
        minimap(g, font, p, mc, width, height);
    }

    // ------------------------------------------------------------------ top panel

    private static void topPanel(GuiGraphics g, Font font, HudPacket p, int width) {
        int cx = width / 2;
        int w = Math.min(320, width - 40);
        boolean names = !p.leftName().isEmpty() || !p.rightName().isEmpty();
        int rows = p.info().size();
        int h = 8 + (names ? 12 : 0) + rows * 12 + (p.objectives().isEmpty() ? 0 : 24);
        g.fill(cx - w / 2, 4, cx + w / 2, 4 + h, PANEL);
        g.fill(cx - w / 2, 4, cx + w / 2, 6, ACCENT);
        int y = 9;
        if (names) {
            g.drawString(font, p.leftName(), cx - w / 2 + 8, y, p.leftColor(), false);
            g.drawString(font, p.rightName(), cx + w / 2 - 8 - font.width(p.rightName()), y, p.rightColor(), false);
            y += 12;
        }
        for (HudPacket.InfoLine l : p.info()) {
            g.drawCenteredString(font, Component.translatable(l.key(), l.arg1(), l.arg2()), cx, y, l.color());
            y += 12;
        }
        List<HudPacket.ObjectiveStatus> objs = p.objectives();
        int n = objs.size();
        for (int i = 0; i < n; i++) {
            HudPacket.ObjectiveStatus o = objs.get(i);
            int slotW = (w - 16) / Math.max(1, n);
            int x0 = cx - w / 2 + 8 + i * slotW;
            g.drawString(font, Component.translatable("hud.frontline.objective", o.id(), o.percent()), x0, y + 1, o.ownerColor(), false);
            g.fill(x0, y + 12, x0 + slotW - 6, y + 15, BG);
            g.fill(x0, y + 12, x0 + (slotW - 6) * Math.max(0, Math.min(100, o.percent())) / 100, y + 15, ACCENT);
        }
    }

    // ------------------------------------------------------------------ player bars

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

    private static void squad(GuiGraphics g, Font font, HudPacket p, int width) {
        int y = 12;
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
            int kc = teamColor(p, e.killerTeam());
            int vc = teamColor(p, e.victimTeam());
            g.fill(x - 3, y - 2, width - 5, y + 10, PANEL);
            if (!left.isEmpty()) {
                g.drawString(font, e.killer(), x, y, kc, false);
                g.drawString(font, "  >  ", x + font.width(e.killer()), y, SECONDARY, false);
            }
            g.drawString(font, e.victim(), x + font.width(left), y, vc, false);
            y += 14;
        }
    }

    /** Team colours are known for the two-sided mode; other modes show plain names. */
    private static int teamColor(HudPacket p, int team) {
        if (p.mode() != 0) {
            return TEXT;
        }
        return team == 0 ? p.leftColor() : p.rightColor();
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
        } else if (p.respawnTicks() > 0 && p.respawnTicks() < 2000) {
            g.drawCenteredString(font, Component.translatable("hud.frontline.respawn", (p.respawnTicks() + 19) / 20),
                    cx, height / 2 - 20, WARNING);
        } else if (p.life() >= 2 && p.mode() == 1) {
            g.drawCenteredString(font, Component.translatable("hud.br.spectating"), cx, height / 2 - 20, WARNING);
        }
    }

    // ------------------------------------------------------------------ minimap (radar: rotates with the view)

    private static void minimap(GuiGraphics g, Font font, HudPacket p, Minecraft mc, int width, int height) {
        if (mc.player == null) {
            return;
        }
        int size = Math.min(104, height / 3);
        int x1 = width - size - 10;
        int y1 = height - size - 12;
        int half = size / 2;
        int mx = x1 + half;
        int my = y1 + half;
        double yaw = Math.toRadians(mc.player.getYRot());
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        double px = mc.player.getX();
        double pz = mc.player.getZ();
        float scale = half / MAP_RANGE;

        g.fill(x1 - 1, y1 - 1, x1 + size + 1, y1 + size + 1, ACCENT);
        g.fill(x1, y1, x1 + size, y1 + size, 0xCC141414);

        for (HudPacket.Marker m : p.markers()) {
            if (m.radius() > 0 && (m.type() == HudPacket.MARKER_ZONE || m.type() == HudPacket.MARKER_NEXT_ZONE)) {
                int color = m.type() == HudPacket.MARKER_ZONE ? 0xFF4DA6FF : 0xFFE6E6E6;
                for (int k = 0; k < 72; k++) {
                    double ang = Math.PI * 2.0D * k / 72.0D;
                    int[] s = toMap(m.x() + Math.cos(ang) * m.radius(), m.z() + Math.sin(ang) * m.radius(), px, pz, cos, sin, scale, mx, my);
                    if (Math.abs(s[0] - mx) < half && Math.abs(s[1] - my) < half) {
                        g.fill(s[0], s[1], s[0] + 1, s[1] + 1, color);
                    }
                }
            }
        }
        for (HudPacket.ObjectiveStatus o : p.objectives()) {
            int[] s = clamp(toMap(o.x(), o.z(), px, pz, cos, sin, scale, mx, my), mx, my, half - 3);
            g.fill(s[0] - 3, s[1] - 3, s[0] + 3, s[1] + 3, o.ownerColor());
            g.drawString(font, o.id(), s[0] - font.width(o.id()) / 2, s[1] - 12, TEXT, false);
        }
        for (HudPacket.SquadEntry sq : p.squad()) {
            if (sq.life() >= 2) {
                continue;
            }
            int[] s = toMap(sq.x(), sq.z(), px, pz, cos, sin, scale, mx, my);
            if (Math.abs(s[0] - mx) < half - 2 && Math.abs(s[1] - my) < half - 2) {
                g.fill(s[0] - 1, s[1] - 1, s[0] + 2, s[1] + 2, sq.life() == 1 ? WARNING : ARMOR);
            }
        }
        for (HudPacket.Marker m : p.markers()) {
            if (m.type() == HudPacket.MARKER_ZONE || m.type() == HudPacket.MARKER_NEXT_ZONE) {
                continue;
            }
            int[] s = toMap(m.x(), m.z(), px, pz, cos, sin, scale, mx, my);
            if (Math.abs(s[0] - mx) >= half - 2 || Math.abs(s[1] - my) >= half - 2) {
                continue;
            }
            int color = m.type() == HudPacket.MARKER_ENEMY ? WARNING : m.type() == HudPacket.MARKER_AIRDROP ? 0xFFFFE066 : TEXT;
            int r = m.type() == HudPacket.MARKER_AIRDROP ? 2 : 1;
            g.fill(s[0] - r, s[1] - r, s[0] + r + 1, s[1] + r + 1, color);
        }
        g.fill(mx - 1, my - 2, mx + 2, my + 2, ACCENT);               // you (the map turns with your view)
        g.fill(mx, my - 4, mx + 1, my - 2, ACCENT);
    }

    /** World position -> minimap pixel, rotated so that "up" is where the player looks. */
    private static int[] toMap(double wx, double wz, double px, double pz, double cos, double sin, float scale, int mx, int my) {
        double dx = wx - px;
        double dz = wz - pz;
        double sx = -dx * cos - dz * sin;
        double sy = dx * sin - dz * cos;
        return new int[]{(int) Math.round(mx + sx * scale), (int) Math.round(my + sy * scale)};
    }

    private static int[] clamp(int[] s, int mx, int my, int limit) {
        return new int[]{Math.max(mx - limit, Math.min(mx + limit, s[0])), Math.max(my - limit, Math.min(my + limit, s[1]))};
    }
}

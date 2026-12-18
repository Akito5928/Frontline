package com.frontline.client.screen;

import com.frontline.client.ClientState;
import com.frontline.client.MenuActions;
import com.frontline.faction.Faction;
import com.frontline.faction.FactionPicker;
import com.frontline.faction.FactionRegistry;
import com.frontline.game.StartParams;
import com.frontline.loadout.ClassDefinition;
import com.frontline.map.MapDefinition;
import com.frontline.map.MapLoader;
import com.frontline.map.ObjectiveDef;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Last page of the deploy flow: what is about to happen, then DEPLOY. */
public class BriefingScreen extends FlScreenBase {
    private MapDefinition map;

    public BriefingScreen(Screen parent) {
        super(Component.translatable("screen.frontline.briefing.title"), parent);
    }

    @Override
    protected void init() {
        ClientState.launchError = "";
        map = null;
        if (ClientState.mode == StartParams.FRONTLINE) {
            try {
                map = MapLoader.load(ClientState.sizeForMode() >= 16 ? "frontline_xl" : "frontline_large");
            } catch (RuntimeException e) {
                map = null;
            }
        }
        navButtons(Component.translatable("screen.frontline.briefing.deploy"), () -> MenuActions.deploy(this.minecraft, this));
    }

    private int line(GuiGraphics g, Component text, int x, int y, int color) {
        g.drawString(this.font, text, x, y, color, false);
        return y + 12;
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        List<Faction> all = FactionRegistry.all();
        int idx = FactionPicker.normalize(ClientState.factionIdx, all.size());
        Faction own = all.get(idx);
        int x = 50;
        int w = this.width - 150;
        g.fill(x, contentTop() + 4, x + w, contentBottom(), PANEL);
        g.fill(x, contentTop() + 4, x + w, contentTop() + 7, ACCENT);
        int y = contentTop() + 16;
        int mode = ClientState.mode;
        g.drawString(this.font, Component.translatable("screen.frontline.mode.name." + StartParams.modeKey(mode)), x + 14, y, ACCENT, false);
        y += 16;
        if (mode == StartParams.FRONTLINE) {
            Faction enemy = all.get(FactionPicker.enemyOf(idx, all.size()));
            boolean attackers = ClientState.team == 0;
            y = line(g, Component.translatable("screen.frontline.briefing.sides",
                    (attackers ? own : enemy).name(), (attackers ? enemy : own).name()), x + 14, y, TEXT);
            y = line(g, Component.translatable(attackers ? "screen.frontline.briefing.you_attack" : "screen.frontline.briefing.you_defend"),
                    x + 14, y, 0xFF000000 | own.color());
            if (map != null) {
                for (int s = 0; s < map.sectorCount() && y < contentBottom() - 70; s++) {
                    StringBuilder ids = new StringBuilder();
                    for (ObjectiveDef o : map.objectivesIn(s)) {
                        ids.append(o.id()).append("  ");
                    }
                    y = line(g, Component.translatable("screen.frontline.briefing.sector", s + 1, ids.toString().trim()), x + 14, y, SECONDARY);
                }
            }
            int size = ClientState.sizeForMode();
            y = line(g, Component.translatable("screen.frontline.briefing.match", size, size, diffName()), x + 14, y + 4, TEXT);
        } else if (mode == StartParams.STANDOFF) {
            int teams = ClientState.formatForMode();
            for (int t = 0; t < teams && y < contentBottom() - 70; t++) {
                Faction f = all.get(FactionPicker.normalize(idx + t, all.size()));
                y = line(g, Component.literal((t == 0 ? "> " : "   ") + f.name()), x + 14, y, 0xFF000000 | f.color());
            }
            y = line(g, Component.translatable("screen.frontline.briefing.standoff", teams, ClientState.sizeForMode(), diffName()),
                    x + 14, y + 4, TEXT);
        } else {
            y = line(g, Component.translatable("screen.frontline.briefing.br", ClientState.sizeForMode(),
                    Component.translatable("screen.frontline.setup.format." + ClientState.formatForMode()).getString(), diffName()),
                    x + 14, y, TEXT);
        }
        ClassDefinition c = ClientState.currentClass();
        if (mode != StartParams.BATTLE_ROYALE && c != null) {
            String primary = c.primaries().get(Math.floorMod(ClientState.primaryIdx, c.primaries().size()));
            y = line(g, Component.translatable("screen.frontline.briefing.loadout",
                    Component.translatable("class.frontline." + c.id()).getString(), prettyWeapon(primary)), x + 14, y, TEXT);
        }
        drawWrapped(g, Component.translatable("screen.frontline.briefing.rules." + StartParams.modeKey(mode)), x + 14, y + 6, w - 28, SECONDARY);
        if (!ClientState.launchError.isEmpty()) {
            g.drawString(this.font, ClientState.launchError, x + 14, contentBottom() - 14, WARNING, false);
        }
    }

    private static String diffName() {
        return Component.translatable("difficulty.frontline." + ClientState.DIFFICULTIES[ClientState.difficultyIdx % ClientState.DIFFICULTIES.length]).getString();
    }
}

package com.frontline.client.screen;

import com.frontline.client.ClientState;
import com.frontline.client.MenuActions;
import com.frontline.faction.Faction;
import com.frontline.faction.FactionPicker;
import com.frontline.faction.FactionRegistry;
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
        try {
            this.map = MapLoader.load("frontline_large");
        } catch (RuntimeException e) {
            this.map = null;
        }
    }

    @Override
    protected void init() {
        ClientState.launchError = "";
        navButtons(Component.translatable("screen.frontline.briefing.deploy"), () -> MenuActions.deploy(this.minecraft, this));
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        List<Faction> all = FactionRegistry.all();
        int idx = FactionPicker.normalize(ClientState.factionIdx, all.size());
        Faction own = all.get(idx);
        Faction enemy = all.get(FactionPicker.enemyOf(idx, all.size()));
        boolean attackers = ClientState.team == 0;
        ClassDefinition c = ClientState.currentClass();
        int x = 60;
        int w = this.width - 190;
        g.fill(x, 76, x + w, this.height - 60, PANEL);
        g.fill(x, 76, x + w, 79, ACCENT);
        int y = 92;
        g.drawString(this.font, "FRONTLINE - " + (map == null ? "?" : map.id().toUpperCase().replace('_', ' ')), x + 14, y, ACCENT, false);
        y += 18;
        g.drawString(this.font, Component.translatable("screen.frontline.briefing.sides",
                (attackers ? own : enemy).name(), (attackers ? enemy : own).name()), x + 14, y, TEXT, false);
        y += 14;
        g.drawString(this.font, Component.translatable(attackers ? "screen.frontline.briefing.you_attack" : "screen.frontline.briefing.you_defend"),
                x + 14, y, 0xFF000000 | own.color(), false);
        y += 20;
        if (map != null) {
            for (int s = 0; s < map.sectorCount(); s++) {
                StringBuilder ids = new StringBuilder();
                for (ObjectiveDef o : map.objectivesIn(s)) {
                    ids.append(o.id()).append("  ");
                }
                g.drawString(this.font, Component.translatable("screen.frontline.briefing.sector", s + 1, ids.toString().trim()),
                        x + 14, y, SECONDARY, false);
                y += 12;
            }
        }
        y += 8;
        if (c != null) {
            String primary = c.primaries().get(Math.floorMod(ClientState.primaryIdx, c.primaries().size()));
            g.drawString(this.font, Component.translatable("screen.frontline.briefing.loadout",
                    Component.translatable("class.frontline." + c.id()).getString(), prettyWeapon(primary)), x + 14, y, TEXT, false);
            y += 14;
        }
        int size = ClientState.SIZES[ClientState.sizeIdx % ClientState.SIZES.length];
        g.drawString(this.font, Component.translatable("screen.frontline.briefing.match", size, size,
                Component.translatable("difficulty.frontline." + ClientState.DIFFICULTIES[ClientState.difficultyIdx % 3]).getString()),
                x + 14, y, TEXT, false);
        y += 22;
        drawWrapped(g, Component.translatable("screen.frontline.briefing.rules"), x + 14, y, w - 28, SECONDARY);
        if (!ClientState.launchError.isEmpty()) {
            g.drawString(this.font, ClientState.launchError, x + 14, this.height - 80, WARNING, false);
        }
    }
}

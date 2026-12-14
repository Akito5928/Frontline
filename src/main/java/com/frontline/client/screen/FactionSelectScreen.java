package com.frontline.client.screen;

import com.frontline.client.ClientState;
import com.frontline.faction.Faction;
import com.frontline.faction.FactionPicker;
import com.frontline.faction.FactionRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Faction select (cosmetic only: names and colours, never stats). Also used as the PERSONNEL page. */
public class FactionSelectScreen extends FlScreenBase {
    private final boolean inFlow;
    private final List<Button> buttons = new ArrayList<>();

    public FactionSelectScreen(Screen parent, boolean inFlow) {
        super(Component.translatable(inFlow ? "screen.frontline.faction.title" : "screen.frontline.personnel.title"), parent);
        this.inFlow = inFlow;
    }

    private void refresh() {
        List<Faction> all = FactionRegistry.all();
        for (int i = 0; i < buttons.size(); i++) {
            boolean sel = i == FactionPicker.normalize(ClientState.factionIdx, all.size());
            buttons.get(i).setMessage(Component.literal((sel ? "> " : "   ") + all.get(i).name()));
        }
    }

    @Override
    protected void init() {
        buttons.clear();
        List<Faction> all = FactionRegistry.all();
        for (int i = 0; i < all.size(); i++) {
            final int index = i;
            buttons.add(menuButton(60, 90 + i * 27, 250, Component.literal(all.get(i).name()), b -> {
                ClientState.factionIdx = index;
                refresh();
            }));
        }
        refresh();
        navButtons(inFlow ? Component.translatable("screen.frontline.nav.next") : null,
                inFlow ? () -> this.minecraft.setScreen(new ClassSelectScreen(this, true)) : null);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        List<Faction> all = FactionRegistry.all();
        int idx = FactionPicker.normalize(ClientState.factionIdx, all.size());
        Faction f = all.get(idx);
        Faction enemy = all.get(FactionPicker.enemyOf(idx, all.size()));
        int x = 340;
        g.fill(x, 80, this.width - 90, 250, PANEL);
        g.fill(x, 80, x + 6, 250, 0xFF000000 | f.color());
        g.fill(x + 20, 96, x + 76, 152, 0xFF000000 | f.color());
        g.drawString(this.font, f.name(), x + 90, 104, TEXT, false);
        g.drawString(this.font, f.tagline(), x + 90, 120, SECONDARY, false);
        drawWrapped(g, Component.translatable("screen.frontline.faction.note"), x + 20, 168, this.width - x - 130, SECONDARY);
        g.drawString(this.font, Component.translatable("screen.frontline.faction.enemy", enemy.name()), x + 20, 222,
                0xFF000000 | enemy.color(), false);
    }
}

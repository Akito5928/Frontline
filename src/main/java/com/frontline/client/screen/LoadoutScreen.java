package com.frontline.client.screen;

import com.frontline.client.ClientState;
import com.frontline.loadout.ClassDefinition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Loadout: primary weapon of the chosen class. Attachments are not implemented yet and the screen says so. */
public class LoadoutScreen extends FlScreenBase {
    private final boolean inFlow;
    private final List<Button> buttons = new ArrayList<>();

    public LoadoutScreen(Screen parent, boolean inFlow) {
        super(Component.translatable("screen.frontline.loadout.title"), parent);
        this.inFlow = inFlow;
    }

    private void refresh() {
        ClassDefinition c = ClientState.currentClass();
        if (c == null) {
            return;
        }
        int sel = Math.floorMod(ClientState.primaryIdx, c.primaries().size());
        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).setMessage(Component.literal((i == sel ? "> " : "   ") + prettyWeapon(c.primaries().get(i))));
        }
    }

    @Override
    protected void init() {
        buttons.clear();
        ClassDefinition c = ClientState.currentClass();
        if (c != null) {
            for (int i = 0; i < c.primaries().size(); i++) {
                final int index = i;
                buttons.add(menuButton(60, 90 + i * 27, 250, Component.literal(c.primaries().get(i)), b -> {
                    ClientState.primaryIdx = index;
                    refresh();
                }));
            }
            refresh();
        }
        navButtons(Component.translatable(inFlow ? "screen.frontline.nav.next" : "screen.frontline.nav.done"), () -> {
            if (inFlow) {
                this.minecraft.setScreen(new BriefingScreen(this));
            } else {
                this.minecraft.setScreen(new FlTitleScreen());
            }
        });
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        ClassDefinition c = ClientState.currentClass();
        int x = 340;
        g.fill(x, 80, this.width - 90, 270, PANEL);
        g.fill(x, 80, x + 6, 270, ACCENT);
        if (c == null) {
            g.drawString(this.font, Component.translatable("screen.frontline.class.nodata"), x + 20, 100, WARNING, false);
            return;
        }
        String primary = c.primaries().get(Math.floorMod(ClientState.primaryIdx, c.primaries().size()));
        g.drawString(this.font, Component.translatable("class.frontline." + c.id()), x + 20, 96, ACCENT, false);
        g.drawString(this.font, Component.translatable("screen.frontline.loadout.primary", prettyWeapon(primary)), x + 20, 120, TEXT, false);
        g.drawString(this.font, Component.translatable("screen.frontline.loadout.secondary",
                c.secondary() == null ? "-" : prettyWeapon(c.secondary())), x + 20, 134, TEXT, false);
        g.drawString(this.font, Component.translatable("screen.frontline.loadout.gear", c.armor(), c.medkits()), x + 20, 148, TEXT, false);
        drawWrapped(g, Component.translatable("screen.frontline.loadout.attachments"), x + 20, 180, this.width - x - 130, SECONDARY);
    }
}

package com.frontline.client.screen;

import com.frontline.client.ClientState;
import com.frontline.loadout.ClassDefinition;
import com.frontline.loadout.ClassRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Class select (Assault / Medic / Support / Recon). The lists come from data; the server validates them on deploy. */
public class ClassSelectScreen extends FlScreenBase {
    private final boolean inFlow;
    private final List<Button> buttons = new ArrayList<>();

    public ClassSelectScreen(Screen parent, boolean inFlow) {
        super(Component.translatable("screen.frontline.class.title"), parent);
        this.inFlow = inFlow;
    }

    private void refresh() {
        List<ClassDefinition> classes = ClientState.options;
        ClassDefinition cur = ClientState.currentClass();
        for (int i = 0; i < buttons.size(); i++) {
            boolean sel = classes.get(i) == cur;
            buttons.get(i).setMessage(Component.literal((sel ? "> " : "   ")
                    + Component.translatable("class.frontline." + classes.get(i).id()).getString()));
        }
    }

    @Override
    protected void init() {
        if (ClientState.options.isEmpty()) {
            ClientState.options = ClassRegistry.loadRaw();
        }
        buttons.clear();
        List<ClassDefinition> classes = ClientState.options;
        int step = listStep(Math.max(1, classes.size()));
        for (int i = 0; i < classes.size(); i++) {
            final int index = i;
            buttons.add(menuButton(listX(), contentTop() + 6 + i * step, listW(), step - 3, Component.literal(classes.get(i).id()), b -> {
                ClientState.classIdx = index;
                ClientState.primaryIdx = 0;
                refresh();
            }));
        }
        refresh();
        navButtons(Component.translatable("screen.frontline.nav.next"),
                () -> this.minecraft.setScreen(new LoadoutScreen(this, inFlow)));
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        ClassDefinition c = ClientState.currentClass();
        int x = panelX();
        int bottom = Math.min(contentBottom(), contentTop() + 200);
        g.fill(x, contentTop() + 6, panelRight(), bottom, PANEL);
        g.fill(x, contentTop() + 6, x + 6, bottom, ACCENT);
        if (c == null) {
            g.drawString(this.font, Component.translatable("screen.frontline.class.nodata"), x + 20, contentTop() + 24, WARNING, false);
            return;
        }
        int y = contentTop() + 18;
        g.drawString(this.font, Component.translatable("class.frontline." + c.id()), x + 20, y, ACCENT, false);
        drawWrapped(g, Component.translatable("class.frontline." + c.id() + ".desc"), x + 20, y + 16, panelW() - 36, TEXT);
        y = Math.max(y + 60, bottom - 66);
        g.drawString(this.font, Component.translatable("screen.frontline.class.armor", c.armor()), x + 20, y, SECONDARY, false);
        g.drawString(this.font, Component.translatable("screen.frontline.class.medkits", c.medkits()), x + 20, y + 12, SECONDARY, false);
        StringBuilder gadgets = new StringBuilder();
        for (Map.Entry<String, Integer> e : c.gadgets().entrySet()) {
            gadgets.append(Component.translatable("gadget.frontline." + e.getKey()).getString()).append(" x").append(e.getValue()).append("  ");
        }
        g.drawString(this.font, Component.translatable("screen.frontline.class.gadgets",
                gadgets.length() == 0 ? "-" : gadgets.toString().trim()), x + 20, y + 24, SECONDARY, false);
        g.drawString(this.font, Component.translatable("screen.frontline.class.weapons", c.primaries().size()), x + 20, y + 36, SECONDARY, false);
    }
}

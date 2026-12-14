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

/** Class select (Assault / Medic). The weapon lists come from data; the server validates them on deploy. */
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
        for (int i = 0; i < classes.size(); i++) {
            final int index = i;
            buttons.add(menuButton(60, 90 + i * 27, 250, Component.literal(classes.get(i).id()), b -> {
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
        int x = 340;
        g.fill(x, 80, this.width - 90, 250, PANEL);
        g.fill(x, 80, x + 6, 250, ACCENT);
        if (c == null) {
            g.drawString(this.font, Component.translatable("screen.frontline.class.nodata"), x + 20, 100, WARNING, false);
            return;
        }
        g.drawString(this.font, Component.translatable("class.frontline." + c.id()), x + 20, 96, ACCENT, false);
        drawWrapped(g, Component.translatable("class.frontline." + c.id() + ".desc"), x + 20, 114, this.width - x - 130, TEXT);
        g.drawString(this.font, Component.translatable("screen.frontline.class.armor", c.armor()), x + 20, 190, SECONDARY, false);
        g.drawString(this.font, Component.translatable("screen.frontline.class.medkits", c.medkits()), x + 20, 204, SECONDARY, false);
        g.drawString(this.font, Component.translatable("screen.frontline.class.weapons", c.primaries().size()), x + 20, 218, SECONDARY, false);
    }
}

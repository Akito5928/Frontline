package com.frontline.client.screen;

import com.frontline.client.AttachmentCatalog;
import com.frontline.client.ClientState;
import com.frontline.loadout.ClassDefinition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Loadout: primary weapon and attachments. The server installs only what TACZ says the weapon accepts. */
public class LoadoutScreen extends FlScreenBase {
    private final boolean inFlow;
    private final List<Button> weaponButtons = new ArrayList<>();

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
        for (int i = 0; i < weaponButtons.size(); i++) {
            weaponButtons.get(i).setMessage(Component.literal((i == sel ? "> " : "   ") + prettyWeapon(c.primaries().get(i))));
        }
    }

    private Component attachmentLabel(int slot) {
        List<String> ids = AttachmentCatalog.slots().getOrDefault(ClientState.ATTACHMENT_SLOTS[slot], List.of());
        int choice = ClientState.ATTACHMENT_CHOICE[slot];
        String name = choice >= 0 && choice < ids.size() ? prettyWeapon(ids.get(choice)) : Component.translatable("screen.frontline.loadout.none").getString();
        return Component.translatable("screen.frontline.loadout.slot." + ClientState.ATTACHMENT_SLOTS[slot], name);
    }

    @Override
    protected void init() {
        weaponButtons.clear();
        ClassDefinition c = ClientState.currentClass();
        if (c != null) {
            int step = listStep(c.primaries().size());
            for (int i = 0; i < c.primaries().size(); i++) {
                final int index = i;
                weaponButtons.add(menuButton(listX(), contentTop() + 6 + i * step, listW(), step - 3,
                        Component.literal(c.primaries().get(i)), b -> {
                            ClientState.primaryIdx = index;
                            refresh();
                        }));
            }
            refresh();
        }
        int slots = ClientState.ATTACHMENT_SLOTS.length;
        int step = Math.max(16, Math.min(22, (contentBottom() - contentTop() - 40) / slots));
        int x = panelX();
        int y0 = contentBottom() - slots * step - 2;
        for (int i = 0; i < slots; i++) {
            final int slot = i;
            if (AttachmentCatalog.slots().getOrDefault(ClientState.ATTACHMENT_SLOTS[i], List.of()).isEmpty()) {
                continue;
            }
            menuButton(x + 12, y0 + i * step, panelW() - 24, step - 2, attachmentLabel(i), b -> {
                List<String> ids = AttachmentCatalog.slots().getOrDefault(ClientState.ATTACHMENT_SLOTS[slot], List.of());
                int next = ClientState.ATTACHMENT_CHOICE[slot] + 1;
                ClientState.ATTACHMENT_CHOICE[slot] = next >= ids.size() ? -1 : next;
                b.setMessage(attachmentLabel(slot));
            });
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
        int x = panelX();
        g.fill(x, contentTop() + 6, panelRight(), contentBottom(), PANEL);
        g.fill(x, contentTop() + 6, x + 6, contentBottom(), ACCENT);
        if (c == null) {
            g.drawString(this.font, Component.translatable("screen.frontline.class.nodata"), x + 20, contentTop() + 24, WARNING, false);
            return;
        }
        String primary = c.primaries().get(Math.floorMod(ClientState.primaryIdx, c.primaries().size()));
        int y = contentTop() + 14;
        g.drawString(this.font, Component.translatable("class.frontline." + c.id()), x + 16, y, ACCENT, false);
        g.drawString(this.font, Component.translatable("screen.frontline.loadout.primary", prettyWeapon(primary)), x + 16, y + 13, TEXT, false);
        g.drawString(this.font, Component.translatable("screen.frontline.loadout.secondary",
                c.secondary() == null ? "-" : prettyWeapon(c.secondary())), x + 16, y + 25, TEXT, false);
        g.drawString(this.font, Component.translatable("screen.frontline.loadout.attachments"), x + 16, y + 40, SECONDARY, false);
    }
}

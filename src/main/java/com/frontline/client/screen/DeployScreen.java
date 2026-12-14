package com.frontline.client.screen;

import com.frontline.client.ClientState;
import com.frontline.loadout.ClassDefinition;
import com.frontline.network.FLNetwork;
import com.frontline.network.StartRequestPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** DEPLOY menu: team, class, primary weapon, team size. Sends a request; the server validates it. */
public class DeployScreen extends Screen {
    private Button teamBtn;
    private Button classBtn;
    private Button weaponBtn;
    private Button sizeBtn;

    public DeployScreen() {
        super(Component.translatable("screen.frontline.deploy.title"));
    }

    private Component teamLabel() {
        return Component.translatable("screen.frontline.deploy.team",
                Component.translatable(ClientState.team == 0 ? "team.frontline.attackers" : "team.frontline.defenders"));
    }

    private Component classLabel() {
        ClassDefinition c = ClientState.currentClass();
        return Component.translatable("screen.frontline.deploy.class", c == null ? "-" : c.id());
    }

    private Component weaponLabel() {
        ClassDefinition c = ClientState.currentClass();
        if (c == null) {
            return Component.literal("-");
        }
        ClientState.primaryIdx = Math.floorMod(ClientState.primaryIdx, c.primaries().size());
        return Component.translatable("screen.frontline.deploy.weapon", c.primaries().get(ClientState.primaryIdx));
    }

    private Component difficultyLabel() {
        return Component.translatable("screen.frontline.deploy.difficulty",
                Component.translatable("difficulty.frontline." + ClientState.DIFFICULTIES[ClientState.difficultyIdx % 3]));
    }

    private Component sizeLabel() {
        int n = ClientState.SIZES[ClientState.sizeIdx % ClientState.SIZES.length];
        return Component.translatable("screen.frontline.deploy.size", n, n);
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = this.height / 2 - 40;
        teamBtn = this.addRenderableWidget(Button.builder(teamLabel(), b -> {
            ClientState.team ^= 1;
            b.setMessage(teamLabel());
        }).bounds(cx - 110, y, 220, 20).build());
        classBtn = this.addRenderableWidget(Button.builder(classLabel(), b -> {
            if (!ClientState.options.isEmpty()) {
                ClientState.classIdx = (ClientState.classIdx + 1) % ClientState.options.size();
                ClientState.primaryIdx = 0;
            }
            b.setMessage(classLabel());
            weaponBtn.setMessage(weaponLabel());
        }).bounds(cx - 110, y + 24, 220, 20).build());
        weaponBtn = this.addRenderableWidget(Button.builder(weaponLabel(), b -> {
            ClassDefinition c = ClientState.currentClass();
            if (c != null) {
                ClientState.primaryIdx = (ClientState.primaryIdx + 1) % c.primaries().size();
            }
            b.setMessage(weaponLabel());
        }).bounds(cx - 110, y + 48, 220, 20).build());
        sizeBtn = this.addRenderableWidget(Button.builder(sizeLabel(), b -> {
            ClientState.sizeIdx = (ClientState.sizeIdx + 1) % ClientState.SIZES.length;
            b.setMessage(sizeLabel());
        }).bounds(cx - 110, y + 72, 220, 20).build());
        this.addRenderableWidget(Button.builder(difficultyLabel(), b -> {
            ClientState.difficultyIdx = (ClientState.difficultyIdx + 1) % 3;
            b.setMessage(difficultyLabel());
        }).bounds(cx - 110, y + 96, 220, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.frontline.deploy.go"), b -> {
            ClassDefinition c = ClientState.currentClass();
            if (c == null) {
                return;
            }
            String primary = c.primaries().get(Math.floorMod(ClientState.primaryIdx, c.primaries().size()));
            FLNetwork.CHANNEL.sendToServer(new StartRequestPacket((byte) ClientState.team, c.id(), primary,
                    (byte) ClientState.SIZES[ClientState.sizeIdx % ClientState.SIZES.length],
                    (byte) (ClientState.difficultyIdx % 3), (byte) ClientState.factionIdx));
            this.onClose();
        }).bounds(cx - 110, y + 124, 108, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.frontline.test.close"), b -> this.onClose())
                .bounds(cx + 2, y + 124, 108, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xFF141414);
        int cx = this.width / 2;
        int cy = this.height / 2;
        g.fill(cx - 130, cy - 85, cx + 130, cy + 100, 0xFF1D1F21);
        g.fill(cx - 130, cy - 85, cx + 130, cy - 82, 0xFFFF8C00);
        g.drawCenteredString(this.font, this.title, cx, cy - 72, 0xFFFF8C00);
        if (ClientState.options.isEmpty()) {
            g.drawCenteredString(this.font, Component.translatable("screen.frontline.deploy.nodata"), cx, cy + 88, 0xFFFF4D4D);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

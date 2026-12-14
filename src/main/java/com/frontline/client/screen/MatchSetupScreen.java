package com.frontline.client.screen;

import com.frontline.client.ClientState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Match setup: side, match size, BOT difficulty. */
public class MatchSetupScreen extends FlScreenBase {
    private Button sideBtn;
    private Button sizeBtn;
    private Button diffBtn;

    public MatchSetupScreen(Screen parent) {
        super(Component.translatable("screen.frontline.setup.title"), parent);
    }

    private Component sideLabel() {
        return Component.translatable("screen.frontline.setup.side",
                Component.translatable(ClientState.team == 0 ? "team.frontline.attackers" : "team.frontline.defenders"));
    }

    private Component sizeLabel() {
        int n = ClientState.SIZES[ClientState.sizeIdx % ClientState.SIZES.length];
        return Component.translatable("screen.frontline.deploy.size", n, n);
    }

    private Component diffLabel() {
        return Component.translatable("screen.frontline.deploy.difficulty",
                Component.translatable("difficulty.frontline." + ClientState.DIFFICULTIES[ClientState.difficultyIdx % 3]));
    }

    @Override
    protected void init() {
        int x = this.width / 2 - 130;
        int y = this.height / 2 - 40;
        sideBtn = menuButton(x, y, 260, sideLabel(), b -> {
            ClientState.team ^= 1;
            b.setMessage(sideLabel());
        });
        sizeBtn = menuButton(x, y + 28, 260, sizeLabel(), b -> {
            ClientState.sizeIdx = (ClientState.sizeIdx + 1) % ClientState.SIZES.length;
            b.setMessage(sizeLabel());
        });
        diffBtn = menuButton(x, y + 56, 260, diffLabel(), b -> {
            ClientState.difficultyIdx = (ClientState.difficultyIdx + 1) % 3;
            b.setMessage(diffLabel());
        });
        navButtons(Component.translatable("screen.frontline.nav.next"), () -> this.minecraft.setScreen(new FactionSelectScreen(this, true)));
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        int x = this.width / 2 - 150;
        g.fill(x, this.height / 2 - 60, x + 300, this.height / 2 + 110, PANEL);
        drawWrapped(g, Component.translatable("screen.frontline.setup.hint"), x + 10, this.height / 2 + 62, 280, SECONDARY);
    }
}

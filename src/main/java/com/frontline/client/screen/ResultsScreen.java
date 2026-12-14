package com.frontline.client.screen;

import com.frontline.match.MatchResult;
import com.frontline.network.ResultsPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ResultsScreen extends Screen {
    private final ResultsPacket results;

    public ResultsScreen(ResultsPacket results) {
        super(Component.translatable("screen.frontline.results.title"));
        this.results = results;
    }

    private boolean victory() {
        boolean attackersWon = results.outcome() == MatchResult.Outcome.ATTACKERS_WIN.ordinal();
        boolean iAmAttacker = results.team() == 0;
        return attackersWon == iAmAttacker;
    }

    @Override
    protected void init() {
        this.addRenderableWidget(new FlMenuButton(this.width / 2 - 100, this.height / 2 + 58, 200, 22,
                Component.translatable("screen.frontline.results.menu"),
                b -> com.frontline.client.MenuActions.returnToTitle(this.minecraft)));
        this.addRenderableWidget(new FlMenuButton(this.width / 2 - 100, this.height / 2 + 84, 200, 22,
                Component.translatable("screen.frontline.results.back"), b -> this.onClose()));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xFF141414);
        int cx = this.width / 2;
        int cy = this.height / 2;
        g.fill(cx - 130, cy - 70, cx + 130, cy + 112, 0xFF1D1F21);
        g.fill(cx - 130, cy - 70, cx + 130, cy - 67, victory() ? 0xFFFF8C00 : 0xFFFF4D4D);
        g.drawCenteredString(this.font,
                Component.translatable(victory() ? "screen.frontline.results.victory" : "screen.frontline.results.defeat"),
                cx, cy - 55, victory() ? 0xFFFF8C00 : 0xFFFF4D4D);
        MatchResult.Reason reason = MatchResult.Reason.values()[Math.max(0, Math.min(results.reason(), 2))];
        g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.reason." + reason.name().toLowerCase()),
                cx, cy - 38, 0xFF9CA3AA);
        g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.kills", results.kills()), cx, cy - 10, 0xFFE6E6E6);
        g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.deaths", results.deaths()), cx, cy + 5, 0xFFE6E6E6);
        g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.assists", results.assists()), cx, cy + 20, 0xFFE6E6E6);
        g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.score", results.score()), cx, cy + 35, 0xFFFF8C00);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

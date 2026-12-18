package com.frontline.client.screen;

import com.frontline.client.MenuActions;
import com.frontline.network.ResultsPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Match results (MASTER_SPEC 9.7): outcome, placement (Battle Royale), reason, personal statistics. */
public class ResultsScreen extends Screen {
    private final ResultsPacket results;

    public ResultsScreen(ResultsPacket results) {
        super(Component.translatable("screen.frontline.results.title"));
        this.results = results;
    }

    @Override
    protected void init() {
        int cy = this.height / 2;
        int by = Math.min(cy + 84, this.height - 56);
        this.addRenderableWidget(new FlMenuButton(this.width / 2 - 100, by, 200, 22,
                Component.translatable("screen.frontline.results.menu"), b -> MenuActions.returnToTitle(this.minecraft)));
        this.addRenderableWidget(new FlMenuButton(this.width / 2 - 100, by + 25, 200, 22,
                Component.translatable("screen.frontline.results.back"), b -> this.onClose()));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xFF141414);
        int cx = this.width / 2;
        int top = Math.max(16, this.height / 2 - 100);
        int accent = results.result() == 0 ? 0xFFFF8C00 : results.result() == 2 ? 0xFF9CA3AA : 0xFFFF4D4D;
        g.fill(cx - 140, top, cx + 140, top + 176, 0xFF1D1F21);
        g.fill(cx - 140, top, cx + 140, top + 3, accent);
        String key = results.result() == 0 ? "screen.frontline.results.victory"
                : results.result() == 2 ? "screen.frontline.results.draw" : "screen.frontline.results.defeat";
        g.pose().pushPose();
        g.pose().scale(2.0F, 2.0F, 1.0F);
        g.drawCenteredString(this.font, Component.translatable(key), cx / 2, (top + 12) / 2, accent);
        g.pose().popPose();
        int y = top + 42;
        if (results.placement() > 0) {
            g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.placement", results.placement()), cx, y, 0xFFE6E6E6);
            y += 14;
        }
        g.drawCenteredString(this.font, Component.translatable(results.reasonKey()), cx, y, 0xFF9CA3AA);
        y += 14;
        if (!results.winnerName().isEmpty()) {
            g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.winner", results.winnerName()), cx, y, 0xFFE6E6E6);
        }
        y += 22;
        g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.kills", results.kills()), cx, y, 0xFFE6E6E6);
        g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.deaths", results.deaths()), cx, y + 14, 0xFFE6E6E6);
        g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.assists", results.assists()), cx, y + 28, 0xFFE6E6E6);
        g.drawCenteredString(this.font, Component.translatable("screen.frontline.results.score", results.score()), cx, y + 46, 0xFFFF8C00);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

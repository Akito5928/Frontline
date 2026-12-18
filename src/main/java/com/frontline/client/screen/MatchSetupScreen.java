package com.frontline.client.screen;

import com.frontline.client.ClientState;
import com.frontline.game.StartParams;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/** Match setup. The options depend on the mode: side/size (Frontline), teams/size (Standoff), format/participants (Battle Royale). */
public class MatchSetupScreen extends FlScreenBase {
    public MatchSetupScreen(Screen parent) {
        super(Component.translatable("screen.frontline.setup.title"), parent);
    }

    private Component diffLabel() {
        return Component.translatable("screen.frontline.deploy.difficulty",
                Component.translatable("difficulty.frontline." + ClientState.DIFFICULTIES[ClientState.difficultyIdx % ClientState.DIFFICULTIES.length]));
    }

    private void cycle(int y, Supplier<Component> label, Runnable action) {
        int w = Math.min(300, this.width - 120);
        menuButton(this.width / 2 - w / 2, y, w, label.get(), b -> {
            action.run();
            b.setMessage(label.get());
        });
    }

    @Override
    protected void init() {
        int y = Math.max(contentTop() + 8, (contentTop() + contentBottom()) / 2 - 50);
        int step = 28;
        switch (ClientState.mode) {
            case StartParams.BATTLE_ROYALE -> {
                cycle(y, () -> Component.translatable("screen.frontline.setup.format",
                        Component.translatable("screen.frontline.setup.format." + ClientState.BR_FORMATS[ClientState.brFormatIdx % 3])),
                        () -> ClientState.brFormatIdx = (ClientState.brFormatIdx + 1) % ClientState.BR_FORMATS.length);
                cycle(y + step, () -> Component.translatable("screen.frontline.setup.participants",
                        ClientState.BR_PARTICIPANTS[ClientState.participantsIdx % ClientState.BR_PARTICIPANTS.length]),
                        () -> ClientState.participantsIdx = (ClientState.participantsIdx + 1) % ClientState.BR_PARTICIPANTS.length);
            }
            case StartParams.STANDOFF -> {
                cycle(y, () -> Component.translatable("screen.frontline.setup.teams",
                        ClientState.STANDOFF_TEAMS[ClientState.teamsIdx % ClientState.STANDOFF_TEAMS.length]),
                        () -> ClientState.teamsIdx = (ClientState.teamsIdx + 1) % ClientState.STANDOFF_TEAMS.length);
                cycle(y + step, () -> Component.translatable("screen.frontline.setup.teamsize",
                        ClientState.STANDOFF_SIZES[ClientState.standoffSizeIdx % ClientState.STANDOFF_SIZES.length]),
                        () -> ClientState.standoffSizeIdx = (ClientState.standoffSizeIdx + 1) % ClientState.STANDOFF_SIZES.length);
            }
            default -> {
                cycle(y, () -> Component.translatable("screen.frontline.setup.side",
                        Component.translatable(ClientState.team == 0 ? "team.frontline.attackers" : "team.frontline.defenders")),
                        () -> ClientState.team ^= 1);
                cycle(y + step, () -> Component.translatable("screen.frontline.deploy.size",
                        ClientState.FRONTLINE_SIZES[ClientState.sizeIdx % ClientState.FRONTLINE_SIZES.length],
                        ClientState.FRONTLINE_SIZES[ClientState.sizeIdx % ClientState.FRONTLINE_SIZES.length]),
                        () -> ClientState.sizeIdx = (ClientState.sizeIdx + 1) % ClientState.FRONTLINE_SIZES.length);
            }
        }
        cycle(y + step * 2, this::diffLabel, () -> ClientState.difficultyIdx = (ClientState.difficultyIdx + 1) % ClientState.DIFFICULTIES.length);
        navButtons(Component.translatable("screen.frontline.nav.next"), () -> this.minecraft.setScreen(new FactionSelectScreen(this, true)));
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        int w = Math.min(340, this.width - 100);
        int x = this.width / 2 - w / 2;
        int top = Math.max(contentTop(), (contentTop() + contentBottom()) / 2 - 62);
        g.fill(x, top, x + w, Math.min(contentBottom(), top + 190), PANEL);
        g.fill(x, top, x + w, top + 3, ACCENT);
        int hintY = Math.min(contentBottom() - 22, top + 150);
        drawWrapped(g, Component.translatable("screen.frontline.setup.hint." + StartParams.modeKey(ClientState.mode)),
                x + 10, hintY, w - 20, SECONDARY);
    }
}

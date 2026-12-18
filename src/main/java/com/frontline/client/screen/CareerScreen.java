package com.frontline.client.screen;

import com.frontline.client.CareerStore;
import com.frontline.persistence.CareerData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Career statistics, stored in config/frontline/career.properties. */
public class CareerScreen extends FlScreenBase {
    private CareerData data = new CareerData();

    public CareerScreen(Screen parent) {
        super(Component.translatable("screen.frontline.career.title"), parent);
    }

    @Override
    protected void init() {
        data = CareerStore.load();
        navButtons(null, null);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY) {
        int x = 50;
        int bottom = Math.min(contentBottom(), contentTop() + 170);
        g.fill(x, contentTop() + 6, x + Math.min(320, this.width - 140), bottom, PANEL);
        g.fill(x, contentTop() + 6, x + Math.min(320, this.width - 140), contentTop() + 9, ACCENT);
        int winRate = data.matches == 0 ? 0 : Math.round(100.0F * data.wins / data.matches);
        String kd = data.deaths == 0 ? String.valueOf(data.kills) : String.format("%.2f", data.kills / (double) data.deaths);
        int y = contentTop() + 20;
        String[] keys = {"matches", "wins", "winrate", "kills", "deaths", "assists", "kd"};
        Object[] vals = {data.matches, data.wins, winRate + "%", data.kills, data.deaths, data.assists, kd};
        for (int i = 0; i < keys.length; i++) {
            g.drawString(this.font, Component.translatable("screen.frontline.career." + keys[i]), x + 16, y, SECONDARY, false);
            g.drawString(this.font, String.valueOf(vals[i]), x + 200, y, i == 2 ? ACCENT : TEXT, false);
            y += 18;
        }
        if (data.matches == 0) {
            g.drawString(this.font, Component.translatable("screen.frontline.career.empty"), x, bottom + 6, SECONDARY, false);
        }
    }
}

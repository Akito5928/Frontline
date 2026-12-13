package com.frontline.persistence;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Properties;

/**
 * Versioned career statistics. Stored as plain text so old files can always be read; unknown or broken
 * data falls back to a fresh profile instead of crashing.
 */
public final class CareerData {
    public static final int CURRENT_VERSION = 1;

    public int matches;
    public int wins;
    public int kills;
    public int deaths;
    public int assists;

    public void recordMatch(boolean won, int kills, int deaths, int assists) {
        this.matches++;
        if (won) {
            this.wins++;
        }
        this.kills += kills;
        this.deaths += deaths;
        this.assists += assists;
    }

    public String serialize() {
        Properties p = new Properties();
        p.setProperty("version", String.valueOf(CURRENT_VERSION));
        p.setProperty("matches", String.valueOf(matches));
        p.setProperty("wins", String.valueOf(wins));
        p.setProperty("kills", String.valueOf(kills));
        p.setProperty("deaths", String.valueOf(deaths));
        p.setProperty("assists", String.valueOf(assists));
        StringWriter w = new StringWriter();
        try {
            p.store(w, null);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return w.toString();
    }

    /** Never throws: returns a fresh profile when the text is unreadable or from an unknown version. */
    public static CareerData deserialize(String text) {
        CareerData d = new CareerData();
        try {
            Properties p = new Properties();
            p.load(new StringReader(text));
            int version = Integer.parseInt(p.getProperty("version", "0"));
            if (version < 1 || version > CURRENT_VERSION) {
                return new CareerData();
            }
            d.matches = Math.max(0, Integer.parseInt(p.getProperty("matches", "0")));
            d.wins = Math.max(0, Integer.parseInt(p.getProperty("wins", "0")));
            d.kills = Math.max(0, Integer.parseInt(p.getProperty("kills", "0")));
            d.deaths = Math.max(0, Integer.parseInt(p.getProperty("deaths", "0")));
            d.assists = Math.max(0, Integer.parseInt(p.getProperty("assists", "0")));
            return d;
        } catch (Exception e) {
            return new CareerData();
        }
    }
}

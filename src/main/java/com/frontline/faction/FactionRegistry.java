package com.frontline.faction;

import com.frontline.FrontLineMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Loads /frontline/factions.json (data driven, so factions can be added without code changes). */
public final class FactionRegistry {
    private static List<Faction> factions;

    private FactionRegistry() {}

    public static synchronized List<Faction> all() {
        if (factions == null) {
            factions = load();
        }
        return factions;
    }

    public static Faction get(int index) {
        List<Faction> list = all();
        return list.get(FactionPicker.normalize(index, list.size()));
    }

    private static List<Faction> load() {
        List<Faction> result = new ArrayList<>();
        try (InputStream in = FactionRegistry.class.getResourceAsStream("/frontline/factions.json")) {
            if (in != null) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (JsonElement el : root.getAsJsonArray("factions")) {
                    JsonObject o = el.getAsJsonObject();
                    try {
                        result.add(new Faction(o.get("id").getAsString(), o.get("name").getAsString(),
                                o.has("tagline") ? o.get("tagline").getAsString() : "",
                                Integer.parseInt(o.get("color").getAsString(), 16)));
                    } catch (RuntimeException e) {
                        FrontLineMod.LOGGER.warn("Skipping invalid faction entry: {}", e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            FrontLineMod.LOGGER.error("Failed to load factions.json", e);
        }
        if (result.isEmpty()) {
            result.add(new Faction("atlas", "ATLAS SECURITY", "", 0xFF8C00));
            result.add(new Faction("raven", "RAVEN GROUP", "", 0x2F6FDE));
        }
        return List.copyOf(result);
    }
}

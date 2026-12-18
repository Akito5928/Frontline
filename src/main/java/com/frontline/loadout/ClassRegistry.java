package com.frontline.loadout;

import com.frontline.FrontLineMod;
import com.frontline.weapon.WeaponAdapter;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads classes from /frontline/classes.json and drops any weapon id TACZ does not actually know,
 * so an unverified weapon id can never end up in a loadout.
 */
public final class ClassRegistry {
    private static List<ClassDefinition> classes = List.of();

    private ClassRegistry() {}

    private static java.util.Map<String, Integer> gadgetsOf(JsonObject o) {
        java.util.Map<String, Integer> gadgets = new java.util.LinkedHashMap<>();
        if (o.has("gadgets")) {
            for (java.util.Map.Entry<String, JsonElement> e : o.getAsJsonObject("gadgets").entrySet()) {
                gadgets.put(e.getKey(), e.getValue().getAsInt());
            }
        }
        return gadgets;
    }

    public static List<ClassDefinition> all() {
        return classes;
    }

    public static ClassDefinition get(String id) {
        for (ClassDefinition c : classes) {
            if (c.id().equals(id)) {
                return c;
            }
        }
        return null;
    }

    /**
     * Class list exactly as written in classes.json, without checking weapon ids against TACZ
     * (TACZ data is only available once a world is loaded). The server validates again at match start.
     */
    public static List<ClassDefinition> loadRaw() {
        List<ClassDefinition> raw = new ArrayList<>();
        try (InputStream in = ClassRegistry.class.getResourceAsStream("/frontline/classes.json")) {
            if (in == null) {
                return raw;
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement el : root.getAsJsonArray("classes")) {
                JsonObject o = el.getAsJsonObject();
                List<String> primaries = new ArrayList<>();
                for (JsonElement p : o.getAsJsonArray("primaries")) {
                    primaries.add(p.getAsString());
                }
                raw.add(new ClassDefinition(o.get("id").getAsString(), List.copyOf(primaries),
                        o.has("secondary") ? o.get("secondary").getAsString() : null,
                        o.has("armor") ? o.get("armor").getAsInt() : 50,
                        o.has("medkits") ? o.get("medkits").getAsInt() : 2,
                        gadgetsOf(o), o.has("botPool") ? o.get("botPool").getAsInt() : primaries.size()));
            }
        } catch (Exception e) {
            FrontLineMod.LOGGER.error("Failed to read classes.json", e);
        }
        return raw;
    }

    public static void load(WeaponAdapter adapter) {
        List<ClassDefinition> loaded = new ArrayList<>();
        try (InputStream in = ClassRegistry.class.getResourceAsStream("/frontline/classes.json")) {
            if (in == null) {
                FrontLineMod.LOGGER.error("frontline/classes.json not found");
                return;
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement el : root.getAsJsonArray("classes")) {
                JsonObject o = el.getAsJsonObject();
                String id = o.get("id").getAsString();
                List<String> primaries = new ArrayList<>();
                JsonArray arr = o.getAsJsonArray("primaries");
                for (JsonElement p : arr) {
                    String wid = p.getAsString();
                    ResourceLocation rl = ResourceLocation.tryParse(wid);
                    if (rl != null && adapter.validateWeapon(rl)) {
                        primaries.add(wid);
                    } else {
                        FrontLineMod.LOGGER.warn("Class '{}': weapon '{}' not found in TACZ, skipped", id, wid);
                    }
                }
                String secondary = o.has("secondary") ? o.get("secondary").getAsString() : null;
                if (secondary != null) {
                    ResourceLocation rl = ResourceLocation.tryParse(secondary);
                    if (rl == null || !adapter.validateWeapon(rl)) {
                        FrontLineMod.LOGGER.warn("Class '{}': secondary '{}' not found in TACZ, skipped", id, secondary);
                        secondary = null;
                    }
                }
                if (primaries.isEmpty()) {
                    FrontLineMod.LOGGER.error("Class '{}' has no valid primary weapon and is disabled", id);
                    continue;
                }
                int armor = o.has("armor") ? o.get("armor").getAsInt() : 50;
                int medkits = o.has("medkits") ? o.get("medkits").getAsInt() : 2;
                int botPool = o.has("botPool") ? o.get("botPool").getAsInt() : primaries.size();
                loaded.add(new ClassDefinition(id, List.copyOf(primaries), secondary, armor, medkits, gadgetsOf(o), botPool));
            }
        } catch (Exception e) {
            FrontLineMod.LOGGER.error("Failed to load classes.json", e);
        }
        classes = List.copyOf(loaded);
        FrontLineMod.LOGGER.info("FL_CLASSES_LOADED={}", classes.size());
    }
}

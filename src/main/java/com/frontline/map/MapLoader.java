package com.frontline.map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Loads /frontline/maps/<name>.json. Invalid data gives a clear error instead of a half-built arena. */
public final class MapLoader {
    private MapLoader() {}

    public static MapDefinition load(String name) {
        String path = "/frontline/maps/" + name + ".json";
        try (InputStream in = MapLoader.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Map file not found: " + path);
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject b = root.getAsJsonObject("bounds");
            List<ObjectiveDef> objectives = new ArrayList<>();
            for (JsonElement el : root.getAsJsonArray("objectives")) {
                JsonObject o = el.getAsJsonObject();
                objectives.add(new ObjectiveDef(o.get("id").getAsString(), o.get("sector").getAsInt(),
                        o.get("x").getAsDouble(), o.get("z").getAsDouble()));
            }
            return new MapDefinition(root.get("id").getAsString(),
                    b.get("minX").getAsDouble(), b.get("maxX").getAsDouble(),
                    b.get("minZ").getAsDouble(), b.get("maxZ").getAsDouble(),
                    root.get("attackerSpawnX").getAsDouble(), objectives);
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Invalid map data in " + path + ": " + e.getMessage(), e);
        }
    }

    public static StandoffMap loadStandoff(String name) {
        String path = "/frontline/maps/" + name + ".json";
        try (InputStream in = MapLoader.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Map file not found: " + path);
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject b = root.getAsJsonObject("bounds");
            return new StandoffMap(root.get("id").getAsString(),
                    b.get("minX").getAsDouble(), b.get("maxX").getAsDouble(),
                    b.get("minZ").getAsDouble(), b.get("maxZ").getAsDouble(),
                    spots(root.getAsJsonArray("homes")), spots(root.getAsJsonArray("points")));
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Invalid map data in " + path + ": " + e.getMessage(), e);
        }
    }

    private static List<StandoffMap.Spot> spots(com.google.gson.JsonArray array) {
        List<StandoffMap.Spot> list = new ArrayList<>();
        for (JsonElement el : array) {
            JsonObject o = el.getAsJsonObject();
            list.add(new StandoffMap.Spot(o.get("id").getAsString(), o.get("x").getAsDouble(), o.get("z").getAsDouble()));
        }
        return list;
    }
}

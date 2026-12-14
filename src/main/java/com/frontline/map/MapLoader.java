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
}

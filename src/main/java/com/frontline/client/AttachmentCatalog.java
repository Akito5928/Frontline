package com.frontline.client;

import com.frontline.FrontLineMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Attachment choices per slot (optic, muzzle, grip, laser, stock, magazine) from /frontline/attachments.json.
 * The server checks every id with TACZ for the chosen weapon; what a weapon does not accept is simply not installed.
 */
public final class AttachmentCatalog {
    private static Map<String, List<String>> slots;

    private AttachmentCatalog() {}

    public static synchronized Map<String, List<String>> slots() {
        if (slots == null) {
            slots = load();
        }
        return slots;
    }

    private static Map<String, List<String>> load() {
        Map<String, List<String>> result = new LinkedHashMap<>();
        try (InputStream in = AttachmentCatalog.class.getResourceAsStream("/frontline/attachments.json")) {
            if (in != null) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("slots").entrySet()) {
                    List<String> ids = new ArrayList<>();
                    for (JsonElement id : e.getValue().getAsJsonArray()) {
                        ids.add(id.getAsString());
                    }
                    result.put(e.getKey(), List.copyOf(ids));
                }
            }
        } catch (Exception e) {
            FrontLineMod.LOGGER.error("Failed to read attachments.json", e);
        }
        return result;
    }
}

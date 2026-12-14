package com.frontline.client;

import com.frontline.FrontLineMod;
import com.frontline.persistence.CareerData;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads and writes the career file (config/frontline/career.properties). Broken files fall back to a fresh profile. */
public final class CareerStore {
    private CareerStore() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("frontline").resolve("career.properties");
    }

    public static CareerData load() {
        try {
            Path f = file();
            if (Files.exists(f)) {
                return CareerData.deserialize(Files.readString(f, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            FrontLineMod.LOGGER.warn("Could not read career file: {}", e.getMessage());
        }
        return new CareerData();
    }

    public static void save(CareerData data) {
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Files.writeString(f, data.serialize(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            FrontLineMod.LOGGER.warn("Could not write career file: {}", e.getMessage());
        }
    }
}

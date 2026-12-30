package com.pulseip.settings;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SettingsManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path settingsFile;

    public SettingsManager() {
        this(Path.of(System.getProperty("user.home"), ".kagescan-ip-scan", "settings.json"));
    }

    public SettingsManager(Path settingsFile) {
        this.settingsFile = settingsFile;
    }

    public Path getSettingsFile() {
        return settingsFile;
    }

    public AppSettings load() {
        if (!Files.isReadable(settingsFile)) {
            AppSettings defaults = AppSettings.createDefaults();
            defaults.normalize();
            return defaults;
        }
        try {
            String json = Files.readString(settingsFile, StandardCharsets.UTF_8);
            AppSettings loaded = GSON.fromJson(json, AppSettings.class);
            if (loaded == null) {
                loaded = AppSettings.createDefaults();
            }
            loaded.normalize();
            return loaded;
        } catch (Exception e) {
            AppSettings fallback = AppSettings.createDefaults();
            fallback.normalize();
            return fallback;
        }
    }

    public void save(AppSettings settings) throws IOException {
        settings.normalize();
        Path parent = settingsFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(settingsFile, GSON.toJson(settings), StandardCharsets.UTF_8);
    }
}


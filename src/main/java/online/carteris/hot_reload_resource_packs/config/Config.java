package online.carteris.hot_reload_resource_packs.config;

import online.carteris.hot_reload_resource_packs.HotReloadResourcePacks;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.*;

public class Config {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File CONFIG_FILE = new File("config/hrrp.json");

    public static final int DEFAULT_RELOAD_DELAY = 1000;
    public static final int MIN_RELOAD_DELAY = 0;
    public static final int MAX_RELOAD_DELAY = 10000;

    public boolean enable = true;
    public int reloadDelay = DEFAULT_RELOAD_DELAY;

    public static Config INSTANCE = new Config();

    public static void load() {
        if (!CONFIG_FILE.exists()) {
            INSTANCE = new Config();
            save();
            return;
        }

        try (Reader reader = new FileReader(CONFIG_FILE)) {
            Config loaded = GSON.fromJson(reader, Config.class);
            INSTANCE = loaded != null ? loaded : new Config();
        } catch (Exception e) {
            HotReloadResourcePacks.LOGGER.error("Failed to load Hot Reload Resource Packs config, using defaults.", e);
            INSTANCE = new Config();
        }

        // corrige une valeur éditée à la main hors limites
        INSTANCE.reloadDelay = Math.max(MIN_RELOAD_DELAY, Math.min(MAX_RELOAD_DELAY, INSTANCE.reloadDelay));
        save();
    }

    public static void save() {
        File parent = CONFIG_FILE.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            HotReloadResourcePacks.LOGGER.warn("Failed to create config directory: {}", parent.getAbsolutePath());
        }

        try (Writer writer = new FileWriter(CONFIG_FILE)) {
            GSON.toJson(INSTANCE, writer);
        } catch (IOException e) {
            HotReloadResourcePacks.LOGGER.error("Failed to save Hot Reload Resource Packs config.", e);
        }
    }
}

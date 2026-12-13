package com.simplehomes;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Stores homes in one small YAML file per player (plugins/SimpleHomes/data/UUID.yml).
 * A player's homes are loaded when first needed and dropped from memory when they leave.
 */
public final class HomeStorage {

    private final JavaPlugin plugin;
    private final File dir;
    private final Map<UUID, Map<String, Home>> cache = new HashMap<>();

    public HomeStorage(JavaPlugin plugin) {
        this.plugin = plugin;
        this.dir = new File(plugin.getDataFolder(), "data");
        if (!dir.exists() && !dir.mkdirs()) {
            plugin.getLogger().warning("Could not create data folder " + dir);
        }
    }

    /** The player's live, sorted home map. Changes must be followed by {@link #save(UUID)}. */
    public Map<String, Home> homes(UUID id) {
        return cache.computeIfAbsent(id, this::load);
    }

    public void unload(UUID id) {
        cache.remove(id);
    }

    private File file(UUID id) {
        return new File(dir, id + ".yml");
    }

    private Map<String, Home> load(UUID id) {
        Map<String, Home> out = new TreeMap<>();
        File f = file(id);
        if (!f.exists()) {
            return out;
        }
        try {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(f);
            ConfigurationSection root = yaml.getConfigurationSection("homes");
            if (root == null) {
                return out;
            }
            for (String name : root.getKeys(false)) {
                ConfigurationSection s = root.getConfigurationSection(name);
                if (s == null || s.getString("world") == null) {
                    continue;
                }
                out.put(name, new Home(s.getString("world"),
                        s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                        (float) s.getDouble("yaw"), (float) s.getDouble("pitch")));
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Could not read homes for " + id + ": " + ex.getMessage());
        }
        return out;
    }

    public void save(UUID id) {
        Map<String, Home> homes = cache.get(id);
        if (homes == null) {
            return;
        }
        File f = file(id);
        if (homes.isEmpty()) {
            if (f.exists() && !f.delete()) {
                plugin.getLogger().warning("Could not delete " + f);
            }
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, Home> e : homes.entrySet()) {
            String p = "homes." + e.getKey() + ".";
            Home h = e.getValue();
            yaml.set(p + "world", h.world());
            yaml.set(p + "x", h.x());
            yaml.set(p + "y", h.y());
            yaml.set(p + "z", h.z());
            yaml.set(p + "yaw", (double) h.yaw());
            yaml.set(p + "pitch", (double) h.pitch());
        }
        try {
            yaml.save(f);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save homes for " + id + ": " + ex.getMessage());
        }
    }
}

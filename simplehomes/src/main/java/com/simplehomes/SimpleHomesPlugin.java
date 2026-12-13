package com.simplehomes;

import org.bukkit.command.PluginCommand;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class SimpleHomesPlugin extends JavaPlugin implements Listener {

    private HomeStorage storage;
    private int maxHomes = 3;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        storage = new HomeStorage(this);

        PluginCommand command = getCommand("home");
        if (command == null) {
            getLogger().severe("Command 'home' is missing from plugin.yml - disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        HomeCommand handler = new HomeCommand(this, storage);
        command.setExecutor(handler);
        command.setTabCompleter(handler);
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("SimpleHomes " + getPluginMeta().getVersion() + " enabled (max homes: " + maxHomes + ").");
    }

    private void loadSettings() {
        Object raw = getConfig().get("max-homes");
        int value = 3;
        if (raw instanceof Number n) {
            value = n.intValue();
        } else if (raw != null) {
            getLogger().warning("Config 'max-homes' must be a whole number; using 3.");
        }
        if (value < 1 || value > 100) {
            int clamped = Math.max(1, Math.min(100, value));
            getLogger().warning("Config 'max-homes' = " + value + " is outside 1 - 100; using " + clamped + ".");
            value = clamped;
        }
        maxHomes = value;
    }

    public int maxHomes() {
        return maxHomes;
    }

    /** Free a player's homes from memory when they leave. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        storage.unload(event.getPlayer().getUniqueId());
    }
}

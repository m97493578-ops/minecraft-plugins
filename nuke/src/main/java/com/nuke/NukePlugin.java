package com.nuke;

import com.nuke.commands.NukeCommand;
import com.nuke.items.NukeItems;
import com.nuke.listeners.CraftGuardListener;
import com.nuke.listeners.NukeListener;
import com.nuke.nuke.NukeManager;
import com.nuke.nuke.NukeRegistry;
import com.nuke.recipes.RecipeManager;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class NukePlugin extends JavaPlugin {

    private volatile NukeConfig cfg;
    private NukeItems items;
    private NukeRegistry registry;
    private NukeManager manager;
    private RecipeManager recipes;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadSettings();

        items = new NukeItems(this);
        registry = new NukeRegistry(this);
        manager = new NukeManager(this, registry, items);
        recipes = new RecipeManager(this, items);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new NukeListener(registry, manager, items), this);
        pm.registerEvents(new CraftGuardListener(recipes, items), this);

        PluginCommand command = getCommand("nuke");
        if (command == null) {
            getLogger().severe("Command 'nuke' is missing from plugin.yml - disabling.");
            pm.disablePlugin(this);
            return;
        }
        NukeCommand handler = new NukeCommand(this, items);
        command.setExecutor(handler);
        command.setTabCompleter(handler);

        recipes.register();
        for (World world : getServer().getWorlds()) { // chunks that were already loaded
            for (Chunk chunk : world.getLoadedChunks()) {
                registry.loadChunk(chunk);
            }
        }
        getLogger().info("Nuke " + getPluginMeta().getVersion() + " enabled.");
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.shutdown(); // counting-down Nukes are returned as items
        }
        if (recipes != null) {
            recipes.unregister();
        }
    }

    /** Re-reads config.yml and re-registers the recipes. Invalid values are corrected, never fatal. */
    public void reloadSettings() {
        reloadConfig();
        cfg = NukeConfig.load(getConfig(), getLogger());
        if (recipes != null) {
            recipes.register();
        }
    }

    public NukeConfig cfg() {
        return cfg;
    }

    public NukeManager manager() {
        return manager;
    }

    public RecipeManager recipes() {
        return recipes;
    }

    public void debug(String message) {
        if (cfg != null && cfg.debug()) {
            getLogger().info("[debug] " + message);
        }
    }
}

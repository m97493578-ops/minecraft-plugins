package com.schematicannon;

import com.schematicannon.cannon.CannonManager;
import com.schematicannon.commands.SchematicannonCommands;
import com.schematicannon.listeners.CannonListener;
import com.schematicannon.schematic.SchematicService;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class SchematicannonPlugin extends JavaPlugin {

    private Settings settings;
    private Items items;
    private SchematicService schematics;
    private CannonManager cannons;

    @Override
    public void onEnable() {
        PluginManager pm = getServer().getPluginManager();
        if (pm.getPlugin("FastAsyncWorldEdit") == null && pm.getPlugin("WorldEdit") == null) {
            getLogger().severe("FastAsyncWorldEdit (or WorldEdit) is required but was not found - disabling.");
            pm.disablePlugin(this);
            return;
        }

        saveDefaultConfig();
        settings = Settings.load(getConfig(), getLogger());
        items = new Items(this);
        schematics = new SchematicService(this);
        cannons = new CannonManager(this);

        SchematicannonCommands commands = new SchematicannonCommands(this);
        for (String name : new String[] {"schematicannon", "materials", "materialbook", "missing"}) {
            PluginCommand command = getCommand(name);
            if (command == null) {
                getLogger().severe("Command '" + name + "' is missing from plugin.yml - disabling.");
                pm.disablePlugin(this);
                return;
            }
            command.setExecutor(commands);
            command.setTabCompleter(commands);
        }
        pm.registerEvents(new CannonListener(this), this);

        getLogger().info("Schematicannon " + getPluginMeta().getVersion() + " enabled. Schematics folder: "
                + schematics.folder().getPath());
    }

    @Override
    public void onDisable() {
        if (cannons != null) {
            cannons.shutdown();
        }
    }

    public Settings settings() {
        return settings;
    }

    public Items items() {
        return items;
    }

    public SchematicService schematics() {
        return schematics;
    }

    public CannonManager cannons() {
        return cannons;
    }
}

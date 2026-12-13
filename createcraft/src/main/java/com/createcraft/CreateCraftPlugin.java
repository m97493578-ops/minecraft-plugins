package com.createcraft;

import com.createcraft.commands.CCCommand;
import com.createcraft.config.CCConfig;
import com.createcraft.conveyor.ConveyorManager;
import com.createcraft.items.CCItems;
import com.createcraft.listeners.ChunkListener;
import com.createcraft.listeners.ConveyorListener;
import com.createcraft.listeners.ItemProtectionListener;
import com.createcraft.transport.TransportController;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class CreateCraftPlugin extends JavaPlugin {

    private volatile CCConfig cfg;
    private CCItems itemFactory;
    private ConveyorManager conveyors;
    private TransportController transport;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadSettings();

        itemFactory = new CCItems(this);
        conveyors = new ConveyorManager(this);
        transport = new TransportController(this, conveyors);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new ConveyorListener(conveyors, transport, itemFactory), this);
        pm.registerEvents(new ItemProtectionListener(transport), this);
        pm.registerEvents(new ChunkListener(this, conveyors, transport), this);

        PluginCommand command = getCommand("cc");
        if (command == null) {
            getLogger().severe("Command 'cc' is missing from plugin.yml - disabling.");
            pm.disablePlugin(this);
            return;
        }
        CCCommand handler = new CCCommand(this, itemFactory);
        command.setExecutor(handler);
        command.setTabCompleter(handler);

        // Chunks that were already loaded before this plugin enabled.
        for (World world : getServer().getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                conveyors.loadChunk(chunk);
            }
        }
        transport.start();
        // One-time pass after startup: re-adopt (or clean up) items that still carry the marker.
        getServer().getScheduler().runTask(this, transport::adoptAllLoaded);

        getLogger().info("CreateCraft " + getPluginMeta().getVersion() + " enabled.");
    }

    @Override
    public void onDisable() {
        if (transport != null) {
            transport.stop(); // cancels the task and restores vanilla item behaviour
        }
    }

    /** Re-reads config.yml. Invalid values are corrected, never fatal. */
    public void reloadSettings() {
        reloadConfig();
        cfg = CCConfig.load(getConfig(), getLogger());
    }

    public CCConfig cfg() {
        return cfg;
    }

    public ConveyorManager conveyors() {
        return conveyors;
    }

    public TransportController transport() {
        return transport;
    }

    public void debug(String message) {
        if (cfg != null && cfg.debug()) {
            getLogger().info("[debug] " + message);
        }
    }
}

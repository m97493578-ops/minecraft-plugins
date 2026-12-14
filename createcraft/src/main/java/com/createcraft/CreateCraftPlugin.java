package com.createcraft;

import com.createcraft.commands.CCCommand;
import com.createcraft.config.CCConfig;
import com.createcraft.conveyor.ConveyorManager;
import com.createcraft.items.CCItems;
import com.createcraft.listeners.ChunkListener;
import com.createcraft.listeners.ConveyorListener;
import com.createcraft.listeners.ItemProtectionListener;
import com.createcraft.funnel.FunnelController;
import com.createcraft.funnel.FunnelManager;
import com.createcraft.listeners.DropListener;
import com.createcraft.listeners.FunnelListener;
import com.createcraft.listeners.RecipeListener;
import com.createcraft.recipes.RecipeManager;
import com.createcraft.transport.DropCatcher;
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
    private RecipeManager recipes;
    private DropCatcher dropCatcher;
    private FunnelManager funnels;
    private FunnelController funnelController;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadSettings();

        itemFactory = new CCItems(this);
        conveyors = new ConveyorManager(this);
        transport = new TransportController(this, conveyors);
        recipes = new RecipeManager(this, itemFactory);
        dropCatcher = new DropCatcher(this, conveyors, transport);
        funnels = new FunnelManager(this);
        funnelController = new FunnelController(this, conveyors, funnels, transport, dropCatcher);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new ConveyorListener(conveyors, transport, itemFactory), this);
        pm.registerEvents(new ItemProtectionListener(transport), this);
        pm.registerEvents(new ChunkListener(this, conveyors, transport), this);
        pm.registerEvents(new RecipeListener(recipes, itemFactory), this);
        pm.registerEvents(new DropListener(dropCatcher), this);
        pm.registerEvents(new FunnelListener(funnels, conveyors, itemFactory), this);

        PluginCommand command = getCommand("cc");
        if (command == null) {
            getLogger().severe("Command 'cc' is missing from plugin.yml - disabling.");
            pm.disablePlugin(this);
            return;
        }
        CCCommand handler = new CCCommand(this, itemFactory);
        command.setExecutor(handler);
        command.setTabCompleter(handler);

        recipes.register();

        // Chunks that were already loaded before this plugin enabled.
        for (World world : getServer().getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                conveyors.loadChunk(chunk);
                funnels.loadChunk(chunk);
            }
        }
        transport.start();
        funnelController.start();
        // One-time pass after startup: re-adopt (or clean up) items that still carry the marker.
        getServer().getScheduler().runTask(this, transport::adoptAllLoaded);

        getLogger().info("CreateCraft " + getPluginMeta().getVersion() + " enabled.");
    }

    @Override
    public void onDisable() {
        if (transport != null) {
            transport.stop(); // cancels the task and restores vanilla item behaviour
        }
        if (funnelController != null) {
            funnelController.stop();
        }
        if (dropCatcher != null) {
            dropCatcher.stop();
        }
        if (recipes != null) {
            recipes.unregister();
        }
    }

    /** Re-reads config.yml and re-registers recipes. Invalid values are corrected, never fatal. */
    public void reloadSettings() {
        reloadConfig();
        cfg = CCConfig.load(getConfig(), getLogger());
        if (recipes != null) {
            recipes.register();
        }
        if (funnelController != null) {
            funnelController.start(); // pick up a changed interval
        }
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

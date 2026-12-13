package com.createcraft.listeners;

import com.createcraft.CreateCraftPlugin;
import com.createcraft.conveyor.ConveyorManager;
import com.createcraft.transport.TransportController;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;

/** Keeps belts and transported items consistent with chunk loading and unloading. */
public final class ChunkListener implements Listener {

    private final CreateCraftPlugin plugin;
    private final ConveyorManager conveyors;
    private final TransportController transport;

    public ChunkListener(CreateCraftPlugin plugin, ConveyorManager conveyors, TransportController transport) {
        this.plugin = plugin;
        this.conveyors = conveyors;
        this.transport = transport;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        conveyors.loadChunk(event.getChunk());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        conveyors.unloadChunk(event.getChunk());
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Item item && transport.hasMarker(item)) {
                // Entities and belts can load in either order, so adopt one tick later.
                plugin.getServer().getScheduler().runTask(plugin, () -> transport.adoptMarked(item));
            }
        }
    }

    @EventHandler
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Item item) {
                transport.forget(item.getUniqueId());
            }
        }
    }
}

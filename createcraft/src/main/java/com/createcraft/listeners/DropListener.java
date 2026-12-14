package com.createcraft.listeners;

import com.createcraft.transport.DropCatcher;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;

/** Hands items that players drop (Q) to the {@link DropCatcher}. */
public final class DropListener implements Listener {

    private final DropCatcher catcher;

    public DropListener(DropCatcher catcher) {
        this.catcher = catcher;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        catcher.watch(event.getItemDrop());
    }
}

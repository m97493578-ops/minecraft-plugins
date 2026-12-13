package com.createcraft.listeners;

import com.createcraft.transport.TransportController;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;

/** Stops anything from stealing, merging or destroying items while they ride a belt. */
public final class ItemProtectionListener implements Listener {

    private final TransportController transport;

    public ItemProtectionListener(TransportController transport) {
        this.transport = transport;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMerge(ItemMergeEvent event) {
        if (transport.isTracked(event.getEntity().getUniqueId())
                || transport.isTracked(event.getTarget().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (transport.isTracked(event.getItem().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHopperPickup(InventoryPickupItemEvent event) {
        if (transport.isTracked(event.getItem().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Item item && transport.isTracked(item.getUniqueId())) {
            event.setCancelled(true); // fire, lava, cactus, explosions: items on belts do not disappear
        }
    }
}

package com.schematicannon.listeners;

import com.schematicannon.SchematicannonPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Right-clicking a Dispenser with a Blueprint starts, pauses or resumes the cannon. */
public final class CannonListener implements Listener {

    private final SchematicannonPlugin plugin;

    public CannonListener(SchematicannonPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.DISPENSER) {
            return;
        }
        Player player = event.getPlayer();
        String blueprint = plugin.items().blueprintName(player.getInventory().getItemInMainHand());
        if (blueprint == null) {
            return; // no Blueprint in the main hand: the normal Dispenser GUI opens
        }
        event.setCancelled(true); // do not open the GUI while using the Blueprint
        if (event.getHand() != EquipmentSlot.HAND) {
            return; // the off-hand pass of the same click
        }
        if (!player.hasPermission("schematicannon.use")) {
            player.sendActionBar(Component.text("You do not have permission to fire a Schematicannon.",
                    NamedTextColor.RED));
            return;
        }
        plugin.cannons().toggle(player, block, blueprint);
    }

    /** A cannon's Dispenser must never spit out its supplies when powered by redstone. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent event) {
        if (event.getBlock().getType() == Material.DISPENSER && plugin.cannons().hasJob(event.getBlock())) {
            event.setCancelled(true);
        }
    }
}

package com.createcraft.listeners;

import com.createcraft.conveyor.BlockKey;
import com.createcraft.conveyor.Conveyor;
import com.createcraft.conveyor.ConveyorManager;
import com.createcraft.items.CCItems;
import com.createcraft.transport.TransportController;
import com.createcraft.util.Dirs;
import com.createcraft.util.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Iterator;
import java.util.List;

/** Placement, breaking, wrench use and item insertion for belts. */
public final class ConveyorListener implements Listener {

    private final ConveyorManager conveyors;
    private final TransportController transport;
    private final CCItems items;

    public ConveyorListener(ConveyorManager conveyors, TransportController transport, CCItems items) {
        this.conveyors = conveyors;
        this.transport = transport;
        this.items = items;
    }

    // ------------------------------------------------------------------ placing / breaking

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!items.isBelt(event.getItemInHand())) {
            return;
        }
        BlockFace facing = Dirs.fromYaw(event.getPlayer().getLocation().getYaw());
        conveyors.register(event.getBlockPlaced(), facing);
        event.getPlayer().sendActionBar(Msg.plain("Belt placed, facing " + facing.name().toLowerCase(), NamedTextColor.GRAY));
    }

    /** A wrench in hand never breaks a belt. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWrenchBreak(BlockBreakEvent event) {
        if (conveyors.isConveyor(event.getBlock()) && items.isWrench(event.getPlayer().getInventory().getItemInMainHand())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Msg.plain("Switch items to break this belt.", NamedTextColor.YELLOW));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        BlockKey key = BlockKey.of(block);
        if (conveyors.get(key) == null) {
            return;
        }
        conveyors.unregister(key);
        transport.releaseOnBelt(key); // items on it fall like normal items
        event.setDropItems(false);    // no plain concrete; drop the real belt item instead
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            dropBelt(block);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        explode(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        explode(event.blockList());
    }

    private void explode(List<Block> blocks) {
        Iterator<Block> it = blocks.iterator();
        while (it.hasNext()) {
            Block block = it.next();
            BlockKey key = BlockKey.of(block);
            if (conveyors.get(key) == null) {
                continue;
            }
            it.remove(); // handled here so vanilla does not also drop plain concrete
            conveyors.unregister(key);
            transport.releaseOnBelt(key);
            block.setType(Material.AIR, false);
            dropBelt(block);
        }
    }

    private void dropBelt(Block block) {
        Location at = block.getLocation().add(0.5, 0.5, 0.5);
        block.getWorld().dropItemNaturally(at, items.create(CCItems.Type.BELT, 1));
    }

    /** Belts cannot be pushed or pulled by pistons (would desync the registry). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block b : event.getBlocks()) {
            if (conveyors.isConveyor(b)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block b : event.getBlocks()) {
            if (conveyors.isConveyor(b)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ right click

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        Conveyor belt = conveyors.get(BlockKey.of(block));
        if (belt == null) {
            return;
        }

        Player player = event.getPlayer();
        PlayerInventory inv = player.getInventory();
        ItemStack main = inv.getItemInMainHand();
        boolean wrench = items.isWrench(main);
        boolean holdingBelt = items.isBelt(main);
        boolean empty = main.getType().isAir();
        boolean insertion = !wrench && !holdingBelt && !empty && !player.isSneaking();

        // The event fires once per hand. The off-hand pass must not place or use anything
        // when the main hand already handled this click.
        if (event.getHand() == EquipmentSlot.OFF_HAND) {
            if (wrench || insertion) {
                event.setCancelled(true);
            }
            return;
        }

        if (wrench) {
            event.setCancelled(true); // a wrench never inserts, places or breaks anything
            if (player.isSneaking()) {
                belt.setManual(!belt.manual());
                conveyors.save(belt);
                player.sendActionBar(Msg.plain("Manual mode " + (belt.manual() ? "ON" : "OFF")
                        + " (reserved for future junction routing)", NamedTextColor.AQUA));
            } else {
                belt.setDirection(Dirs.rotateClockwise(belt.direction()));
                conveyors.save(belt);
                player.sendActionBar(Msg.plain("Belt now facing " + belt.direction().name().toLowerCase(),
                        NamedTextColor.AQUA));
            }
            return;
        }

        if (!insertion) {
            return; // empty hand, belt item (vanilla placing) or sneaking (vanilla placing): do nothing special
        }

        event.setCancelled(true); // prevent the held item's vanilla use on the belt block
        String deny = transport.denyReason(belt);
        if (deny != null) {
            player.sendActionBar(Component.text(deny, NamedTextColor.RED));
            return;
        }
        ItemStack single = main.clone();
        single.setAmount(1);
        Item spawned = transport.insert(belt, single);
        if (spawned == null) {
            player.sendActionBar(Component.text("The item could not be placed.", NamedTextColor.RED));
            return;
        }
        if (player.getGameMode() != GameMode.CREATIVE) { // creative consumes nothing
            int left = main.getAmount() - 1;
            if (left <= 0) {
                inv.setItemInMainHand(null);
            } else {
                ItemStack rest = main.clone();
                rest.setAmount(left);
                inv.setItemInMainHand(rest);
            }
        }
    }
}

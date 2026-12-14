package com.createcraft.listeners;

import com.createcraft.conveyor.BlockKey;
import com.createcraft.conveyor.ConveyorManager;
import com.createcraft.funnel.FunnelManager;
import com.createcraft.items.CCItems;
import com.createcraft.util.Msg;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Hopper;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Iterator;
import java.util.List;

/** Placing, breaking and persisting funnels. */
public final class FunnelListener implements Listener {

    private final FunnelManager funnels;
    private final ConveyorManager conveyors;
    private final CCItems items;

    public FunnelListener(FunnelManager funnels, ConveyorManager conveyors, CCItems items) {
        this.funnels = funnels;
        this.conveyors = conveyors;
        this.items = items;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        funnels.loadChunk(event.getChunk());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        funnels.unloadChunk(event.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!items.isFunnel(event.getItemInHand())) {
            return;
        }
        Block block = event.getBlockPlaced();
        if (block.getBlockData() instanceof org.bukkit.block.data.type.Hopper data) {
            data.setFacing(BlockFace.DOWN); // a funnel always points down
            block.setBlockData(data, false);
        }
        funnels.register(block);
        Player player = event.getPlayer();
        if (conveyors.get(BlockKey.of(block).relative(BlockFace.DOWN)) != null) {
            player.sendActionBar(Msg.plain("Leave one block of air between the funnel and the belt so items can "
                    + "drop onto it.", NamedTextColor.YELLOW));
        } else {
            player.sendActionBar(Msg.plain("Funnel placed. Put a smelter or chest above it and a belt below.",
                    NamedTextColor.GRAY));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        BlockKey key = BlockKey.of(block);
        if (!funnels.isFunnel(key)) {
            return;
        }
        funnels.unregister(key);
        event.setDropItems(false); // no plain hopper; the hopper's contents still spill out as usual
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5),
                    items.create(CCItems.Type.FUNNEL, 1));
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
            if (!funnels.isFunnel(key)) {
                continue;
            }
            it.remove(); // handled here: drop the hopper's contents ourselves, then the Funnel item
            funnels.unregister(key);
            World world = block.getWorld();
            Location at = block.getLocation().add(0.5, 0.5, 0.5);
            if (block.getState(false) instanceof Hopper hopper) {
                Inventory inventory = hopper.getInventory();
                for (ItemStack stack : inventory.getContents()) {
                    if (stack != null && !stack.getType().isAir()) {
                        world.dropItemNaturally(at, stack);
                    }
                }
                inventory.clear();
            }
            block.setType(Material.AIR, false);
            world.dropItemNaturally(at, items.create(CCItems.Type.FUNNEL, 1));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block b : event.getBlocks()) {
            if (funnels.isFunnel(BlockKey.of(b))) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block b : event.getBlocks()) {
            if (funnels.isFunnel(BlockKey.of(b))) {
                event.setCancelled(true);
                return;
            }
        }
    }
}

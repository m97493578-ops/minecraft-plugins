package com.createcraft.funnel;

import com.createcraft.CreateCraftPlugin;
import com.createcraft.config.CCConfig;
import com.createcraft.conveyor.BlockKey;
import com.createcraft.conveyor.Conveyor;
import com.createcraft.conveyor.ConveyorManager;
import com.createcraft.transport.DropCatcher;
import com.createcraft.transport.TransportController;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Hopper;
import org.bukkit.entity.Item;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

/**
 * Moves items from funnels onto belts. The funnel is a vanilla hopper, so pulling from a furnace, chest or
 * dropped items above it is handled by vanilla. Every interval, each funnel takes ONE item out of its own
 * inventory and drops it just below itself. The item falls and lands on the belt underneath, where the
 * {@link DropCatcher} hands it to the transport controller.
 *
 * <p>There must be at least one block of air between the funnel and the belt, and the belt must be at most
 * {@code funnel.max-drop} blocks below. A redstone-disabled hopper does not output either.</p>
 */
public final class FunnelController {

    private final CreateCraftPlugin plugin;
    private final ConveyorManager belts;
    private final FunnelManager funnels;
    private final TransportController transport;
    private final DropCatcher catcher;
    private BukkitTask task;

    public FunnelController(CreateCraftPlugin plugin, ConveyorManager belts, FunnelManager funnels,
                            TransportController transport, DropCatcher catcher) {
        this.plugin = plugin;
        this.belts = belts;
        this.funnels = funnels;
        this.transport = transport;
        this.catcher = catcher;
    }

    /** (Re)starts the single funnel task with the current interval. Safe to call repeatedly. */
    public void start() {
        stop();
        long interval = plugin.cfg().funnelIntervalTicks();
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, interval, interval);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        if (funnels.count() == 0) {
            return;
        }
        CCConfig cfg = plugin.cfg();
        for (BlockKey key : funnels.snapshot()) {
            try {
                runFunnel(key, cfg);
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Funnel error at " + key + ": " + ex);
            }
        }
    }

    private void runFunnel(BlockKey key, CCConfig cfg) {
        World world = Bukkit.getWorld(key.world());
        if (world == null || !world.isChunkLoaded(key.x() >> 4, key.z() >> 4)) {
            return;
        }
        Block block = world.getBlockAt(key.x(), key.y(), key.z());
        if (block.getType() != Material.HOPPER) {
            funnels.unregister(key); // the hopper was removed by something that bypassed our events
            return;
        }
        if (block.getBlockData() instanceof org.bukkit.block.data.type.Hopper data && !data.isEnabled()) {
            return; // switched off with redstone
        }
        if (!block.getRelative(BlockFace.DOWN).getType().isAir()) {
            return; // nowhere for the item to fall
        }
        Conveyor belt = findBeltBelow(world, key, cfg.funnelMaxDrop());
        if (belt == null || transport.denyReason(belt) != null) {
            return; // no belt to land on, or it is full / busy
        }
        BlockState state = block.getState(false);
        if (!(state instanceof Hopper hopper)) {
            return;
        }
        Inventory inventory = hopper.getInventory();
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            ItemStack one = stack.clone();
            one.setAmount(1);
            Location at = new Location(world, key.x() + 0.5, key.y() - 0.3, key.z() + 0.5);
            Item dropped = world.dropItem(at, one, item -> {
                item.setVelocity(new Vector(0, 0, 0));
                item.setPickupDelay(40);
            });
            if (!dropped.isValid()) {
                return; // spawning was cancelled by another plugin: keep the item
            }
            if (stack.getAmount() <= 1) {
                inventory.setItem(i, null);
            } else {
                stack.setAmount(stack.getAmount() - 1);
                inventory.setItem(i, stack);
            }
            catcher.watchForced(dropped);
            return;
        }
    }

    /** The first belt below the funnel, reached only through air, at least 2 blocks down. */
    private Conveyor findBeltBelow(World world, BlockKey funnel, int maxDrop) {
        for (int d = 2; d <= maxDrop; d++) {
            Block b = world.getBlockAt(funnel.x(), funnel.y() - d, funnel.z());
            Conveyor belt = belts.get(BlockKey.of(b));
            if (belt != null) {
                return belt;
            }
            if (!b.getType().isAir()) {
                return null;
            }
        }
        return null;
    }
}

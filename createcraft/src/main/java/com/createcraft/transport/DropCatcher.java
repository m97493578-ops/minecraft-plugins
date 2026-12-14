package com.createcraft.transport;

import com.createcraft.CreateCraftPlugin;
import com.createcraft.conveyor.BlockKey;
import com.createcraft.conveyor.Conveyor;
import com.createcraft.conveyor.ConveyorManager;
import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Lets players drop an item onto a belt.
 *
 * <p>A dropped item is watched for a short time. As soon as it comes to rest, the block under it is looked up;
 * if that block is a belt, the transport controller adopts the item. Nothing is scanned: only items that were
 * just dropped by a player are watched, the watch list is capped, and the task only exists while the list is
 * not empty. When no belts are loaded, drops are not watched at all.</p>
 */
public final class DropCatcher {

    private static final int INTERVAL_TICKS = 2;
    /** Give up after this many checks (about 3 seconds), e.g. the item flew off a cliff. */
    private static final int MAX_CHECKS = 30;
    /** The item entity is only added to the world just after PlayerDropItemEvent, so allow a few checks for that. */
    private static final int SPAWN_GRACE = 3;
    private static final int MAX_WATCHED = 256;

    private static final class Watched {
        final Item item;
        int checks;

        Watched(Item item) {
            this.item = item;
        }
    }

    private final CreateCraftPlugin plugin;
    private final ConveyorManager belts;
    private final TransportController transport;
    private final List<Watched> pending = new ArrayList<>();
    private final Location scratch = new Location(null, 0, 0, 0);
    private BukkitTask task;

    public DropCatcher(CreateCraftPlugin plugin, ConveyorManager belts, TransportController transport) {
        this.plugin = plugin;
        this.belts = belts;
        this.transport = transport;
    }

    /** Starts watching a freshly dropped item. */
    public void watch(Item item) {
        if (plugin.cfg().catchDrops()) {
            watchForced(item);
        }
    }

    /** Watches an item whatever the catch-drops setting says (funnels always need it). */
    public void watchForced(Item item) {
        if (belts.count() == 0 || pending.size() >= MAX_WATCHED) {
            return;
        }
        pending.add(new Watched(item));
        if (task == null) {
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, INTERVAL_TICKS, INTERVAL_TICKS);
        }
    }

    /** Stops the task and forgets everything. Called when the plugin is disabled. */
    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        pending.clear();
    }

    private void tick() {
        Iterator<Watched> it = pending.iterator();
        while (it.hasNext()) {
            Watched w = it.next();
            Item item = w.item;
            w.checks++;
            if (!item.isValid()) {
                if (w.checks > SPAWN_GRACE) {
                    it.remove(); // picked up, despawned, or the drop was cancelled
                }
                continue;
            }
            if (w.checks > MAX_CHECKS || transport.isTracked(item.getUniqueId())) {
                it.remove();
                continue;
            }
            if (!item.isOnGround()) {
                continue; // still flying or falling
            }
            // It has come to rest: is it on a belt?
            Location l = item.getLocation(scratch);
            BlockKey under = new BlockKey(item.getWorld().getUID(),
                    (int) Math.floor(l.getX()), (int) Math.floor(l.getY() - 0.05), (int) Math.floor(l.getZ()));
            Conveyor belt = belts.get(under);
            if (belt != null && transport.adopt(item, belt)) {
                plugin.debug("Belt caught a dropped item at " + under);
            }
            it.remove();
        }
        if (pending.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }
}

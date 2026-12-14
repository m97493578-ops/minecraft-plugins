package com.createcraft.transport;

import com.createcraft.CreateCraftPlugin;
import com.createcraft.config.CCConfig;
import com.createcraft.conveyor.BlockKey;
import com.createcraft.conveyor.ChunkKey;
import com.createcraft.conveyor.Conveyor;
import com.createcraft.conveyor.ConveyorManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The single transport controller. One repeating task, and it only ever visits item entities
 * that were registered with it - there is no world or entity scan in the tick path.
 *
 * <p>How items stay on the belt: a transported item has gravity switched off, an unlimited
 * lifetime (no despawn), an infinite pickup delay and a persistent marker. Every tick the
 * controller sets its velocity so it travels along the belt direction, is pulled to the lane
 * centre and held at belt height. Entities are moved with velocity, never teleported, and
 * players are never touched.</p>
 */
public final class TransportController {

    /** Items stop this far from the block centre (blocks) at a belt end with no belt ahead. */
    private static final double END_STOP = 0.35;

    /** Inventory types a belt is allowed to push items into. */
    private static final Set<InventoryType> ACCEPTED = EnumSet.of(
            InventoryType.CHEST, InventoryType.BARREL, InventoryType.SHULKER_BOX,
            InventoryType.HOPPER, InventoryType.DISPENSER, InventoryType.DROPPER);

    private enum Result { KEEP, RELEASE, DONE }

    private final CreateCraftPlugin plugin;
    private final ConveyorManager belts;
    private final NamespacedKey marker;

    private final Map<UUID, TransportedItem> items = new HashMap<>();
    private final Map<BlockKey, List<TransportedItem>> onBelt = new HashMap<>();

    // Reused scratch objects: no per-item allocation inside the tick.
    private final Location scratch = new Location(null, 0, 0, 0);
    private final Vector velocity = new Vector();

    private BukkitTask task;

    public TransportController(CreateCraftPlugin plugin, ConveyorManager belts) {
        this.plugin = plugin;
        this.belts = belts;
        this.marker = new NamespacedKey(plugin, "transported");
    }

    // ------------------------------------------------------------------ lifecycle

    public void start() {
        if (task != null) {
            return; // never run two controllers
        }
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    /** Stops the task and returns every tracked item to vanilla behaviour. */
    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (TransportedItem t : items.values()) {
            restore(t.entity);
        }
        items.clear();
        onBelt.clear();
    }

    // ------------------------------------------------------------------ public API

    public boolean isTracked(UUID id) {
        return items.containsKey(id);
    }

    public int trackedCount() {
        return items.size();
    }

    public boolean hasMarker(Item item) {
        return item.getPersistentDataContainer().has(marker, PersistentDataType.BYTE);
    }

    /** Returns null when a new item may be placed on the belt, otherwise a short reason. */
    public String denyReason(Conveyor belt) {
        CCConfig cfg = plugin.cfg();
        if (items.size() >= cfg.maxTrackedItems()) {
            return "The server's conveyor item limit has been reached.";
        }
        List<TransportedItem> list = onBelt.get(belt.key());
        if (list != null) {
            if (list.size() >= cfg.maxItemsPerBelt()) {
                return "This belt is full.";
            }
            double cx = belt.key().x() + 0.5;
            double cz = belt.key().z() + 0.5;
            double min2 = cfg.itemSpacing() * cfg.itemSpacing();
            for (int i = 0; i < list.size(); i++) {
                TransportedItem o = list.get(i);
                double dx = o.x - cx;
                double dz = o.z - cz;
                if (dx * dx + dz * dz < min2) {
                    return "Something is already in that spot.";
                }
            }
        }
        return null;
    }

    /** Spawns one item entity on the belt and starts transporting it. Null when it could not spawn. */
    public Item insert(Conveyor belt, ItemStack stack) {
        BlockKey k = belt.key();
        World world = Bukkit.getWorld(k.world());
        if (world == null) {
            return null;
        }
        double y = k.y() + 1.0 + plugin.cfg().surfaceOffset();
        Location loc = new Location(world, k.x() + 0.5, y, k.z() + 0.5);
        Item item = world.dropItem(loc, stack, this::prepare); // prepared BEFORE it enters the world
        if (!item.isValid()) {
            return null; // spawn was cancelled by another plugin
        }
        track(item, belt);
        return item;
    }

    /** Releases every item riding on a belt block (belt broken, exploded, moved...). */
    public void releaseOnBelt(BlockKey key) {
        List<TransportedItem> list = onBelt.remove(key);
        if (list == null) {
            return;
        }
        for (TransportedItem t : list) {
            items.remove(t.entity.getUniqueId());
            restore(t.entity);
        }
    }

    /** Forgets an entity whose chunk unloaded. The marker stays so it is re-adopted on load. */
    public void forget(UUID id) {
        TransportedItem t = items.remove(id);
        if (t != null) {
            unlink(t);
        }
    }

    /** Re-adopts an item that carries the transport marker (after a chunk load or restart). */
    public void adoptMarked(Item item) {
        if (!item.isValid() || items.containsKey(item.getUniqueId()) || !hasMarker(item)) {
            return;
        }
        Location l = item.getLocation(scratch);
        BlockKey key = new BlockKey(item.getWorld().getUID(),
                (int) Math.floor(l.getX()), (int) Math.floor(l.getY() - 0.5), (int) Math.floor(l.getZ()));
        Conveyor belt = belts.get(key);
        if (belt == null) {
            restore(item); // the belt is gone: back to normal vanilla item
            return;
        }
        prepare(item);
        track(item, belt);
    }

    /**
     * Takes over an item entity that came to rest on a belt (a player dropped it there).
     * Returns false, leaving the item a normal vanilla item, when it is already tracked or a limit is reached.
     */
    public boolean adopt(Item item, Conveyor belt) {
        if (!item.isValid() || items.containsKey(item.getUniqueId())) {
            return false;
        }
        CCConfig cfg = plugin.cfg();
        if (items.size() >= cfg.maxTrackedItems()) {
            return false;
        }
        List<TransportedItem> list = onBelt.get(belt.key());
        if (list != null && list.size() >= cfg.maxItemsPerBelt()) {
            return false;
        }
        prepare(item);
        track(item, belt);
        return true;
    }

    /** One-time scan used at startup only, to clean up or re-adopt marked items. */
    public void adoptAllLoaded() {
        for (World world : plugin.getServer().getWorlds()) {
            for (Item item : world.getEntitiesByClass(Item.class)) {
                if (hasMarker(item)) {
                    adoptMarked(item);
                }
            }
        }
    }

    // ------------------------------------------------------------------ item flags

    private void prepare(Item item) {
        item.setGravity(false);
        item.setUnlimitedLifetime(true);
        item.setPickupDelay(Short.MAX_VALUE); // 32767 = can never be picked up
        item.setCanMobPickup(false);
        item.setVelocity(new Vector(0, 0, 0));
        item.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
    }

    private void restore(Item item) {
        if (!item.isValid()) {
            return;
        }
        item.setGravity(true);
        item.setUnlimitedLifetime(false);
        item.setPickupDelay(10);
        item.setCanMobPickup(true);
        item.getPersistentDataContainer().remove(marker);
    }

    private void track(Item item, Conveyor belt) {
        if (items.containsKey(item.getUniqueId())) {
            return; // no duplicate registration
        }
        TransportedItem t = new TransportedItem(item, belt.key(), belt.direction());
        Location l = item.getLocation(scratch);
        t.x = l.getX();
        t.y = l.getY();
        t.z = l.getZ();
        t.waitTicks = plugin.cfg().inventoryRetryTicks();
        items.put(item.getUniqueId(), t);
        onBelt.computeIfAbsent(belt.key(), k -> new ArrayList<>(4)).add(t);
        plugin.debug("Tracking item " + item.getUniqueId() + " on belt " + belt.key());
    }

    private void unlink(TransportedItem t) {
        List<TransportedItem> list = onBelt.get(t.beltKey);
        if (list != null) {
            list.remove(t);
            if (list.isEmpty()) {
                onBelt.remove(t.beltKey);
            }
        }
    }

    private void relink(TransportedItem t, Conveyor next) {
        unlink(t);
        t.beltKey = next.key();
        onBelt.computeIfAbsent(next.key(), k -> new ArrayList<>(4)).add(t);
    }

    private static boolean chunkLoaded(ChunkKey ck) {
        World w = Bukkit.getWorld(ck.world());
        return w != null && w.isChunkLoaded(ck.x(), ck.z());
    }

    // ------------------------------------------------------------------ tick

    private void tick() {
        if (items.isEmpty()) {
            return;
        }
        CCConfig cfg = plugin.cfg();

        // Pass 1: drop dead entities and refresh cached positions.
        Iterator<TransportedItem> it = items.values().iterator();
        while (it.hasNext()) {
            TransportedItem t = it.next();
            if (!t.entity.isValid()) {
                it.remove();
                unlink(t);
                continue;
            }
            Location l = t.entity.getLocation(scratch);
            t.x = l.getX();
            t.y = l.getY();
            t.z = l.getZ();
        }

        // Pass 2: move.
        it = items.values().iterator();
        while (it.hasNext()) {
            TransportedItem t = it.next();
            Result r;
            try {
                r = step(t, cfg);
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Transport error, releasing item: " + ex);
                r = Result.RELEASE;
            }
            if (r != Result.KEEP) {
                it.remove();
                unlink(t);
                if (r == Result.RELEASE) {
                    restore(t.entity);
                    plugin.debug("Released item " + t.entity.getUniqueId());
                }
            }
        }
    }

    private Result step(TransportedItem t, CCConfig cfg) {
        Conveyor belt = belts.get(t.beltKey);
        if (belt == null) {
            // Belt block was removed - or its chunk simply isn't loaded right now.
            return chunkLoaded(t.beltKey.chunk()) ? Result.RELEASE : Result.KEEP;
        }

        World world = t.entity.getWorld();
        if ((++t.ticks & 15) == 0) {
            BlockKey k = t.beltKey;
            if (world.getBlockAt(k.x(), k.y(), k.z()).getType() != Conveyor.BLOCK_MATERIAL) {
                belts.unregister(k); // block was changed by something that bypassed our events
                return Result.RELEASE;
            }
        }

        // Work out the item's frame on its belt; hop onto the next belt if it has crossed over.
        BlockFace d = belt.direction();
        int dx = 0;
        int dz = 0;
        double along = 0;
        double lat = 0;
        Conveyor next = null;
        for (int hops = 0; ; hops++) {
            d = belt.direction();
            dx = d.getModX();
            dz = d.getModZ();
            BlockKey k = belt.key();
            double rx = t.x - (k.x() + 0.5);
            double rz = t.z - (k.z() + 0.5);
            along = rx * dx + rz * dz;
            lat = -rx * dz + rz * dx;
            next = belts.get(k.relative(d));
            if (next != null && next.direction() == d.getOppositeFace()) {
                next = null; // head-on belts are not a valid output
            }
            if (next != null && along >= 0.5 && hops < 2) {
                relink(t, next);
                belt = next;
                continue;
            }
            break;
        }

        double targetY = belt.key().y() + 1.0 + cfg.surfaceOffset();
        if (Math.abs(t.y - targetY) > 0.75 || Math.abs(lat) > 0.95 || along < -0.95 || along > 1.05) {
            return Result.RELEASE; // knocked off the belt by something else
        }
        t.dir = d;

        double speed = cfg.speedPerTick();
        double limit = next != null ? Double.MAX_VALUE : END_STOP;
        double advance = Math.min(speed, Math.max(0.0, limit - along));
        advance = gapLimit(t, belt, next, dx, dz, cfg.itemSpacing(), advance);

        // Belt end with nothing ahead: try to hand the item to a container.
        BlockKey nk = belt.key().relative(d);
        boolean atEnd = next == null && along >= END_STOP - 0.03;
        if (atEnd && chunkLoaded(nk.chunk())) {
            if (++t.waitTicks >= cfg.inventoryRetryTicks()) {
                t.waitTicks = 0;
                if (tryInsert(t, world, nk)) {
                    t.entity.remove();
                    plugin.debug("Item delivered to container at " + nk);
                    return Result.DONE;
                }
            }
        } else {
            t.waitTicks = cfg.inventoryRetryTicks(); // first attempt is immediate on arrival
        }

        t.distance += advance;
        if (t.distance > cfg.maxDistance()) {
            return Result.RELEASE;
        }

        // Velocity: along the belt, plus a pull toward the lane centre, plus height hold.
        int px = -dz;
        int pz = dx;
        double corr = -Math.max(-speed, Math.min(speed, lat));
        double vx = dx * advance + px * corr;
        double vz = dz * advance + pz * corr;
        double vy = targetY - t.y;
        vy = Math.abs(vy) < 0.002 ? 0.0 : Math.max(-0.1, Math.min(0.1, vy));

        boolean nowMoving = vx != 0.0 || vz != 0.0 || vy != 0.0;
        if (nowMoving || t.moving) { // a stopped item is told to stop once, then left alone
            velocity.setX(vx).setY(vy).setZ(vz);
            t.entity.setVelocity(velocity);
        }
        t.moving = nowMoving;
        return Result.KEEP;
    }

    /** Limits how far an item may advance so it keeps its spacing to the item in front. */
    private double gapLimit(TransportedItem me, Conveyor belt, Conveyor next,
                            int dx, int dz, double spacing, double cap) {
        double best = scan(me, onBelt.get(belt.key()), dx, dz, spacing, cap);
        if (next != null && next.direction() == belt.direction()) {
            best = scan(me, onBelt.get(next.key()), dx, dz, spacing, best);
        }
        return best;
    }

    private double scan(TransportedItem me, List<TransportedItem> list,
                        int dx, int dz, double spacing, double best) {
        if (list == null) {
            return best;
        }
        for (int i = 0; i < list.size(); i++) {
            TransportedItem o = list.get(i);
            if (o == me) {
                continue;
            }
            double ox = o.x - me.x;
            double oz = o.z - me.z;
            double ahead = ox * dx + oz * dz;
            if (ahead <= 0.0) {
                continue;
            }
            double side = Math.abs(-ox * dz + oz * dx);
            if (side > spacing) {
                continue;
            }
            double room = Math.max(0.0, ahead - spacing);
            if (room < best) {
                best = room;
            }
        }
        return best;
    }

    /**
     * Pushes the item's stack into the container at {@code target}.
     * Handles partial insertion: whatever does not fit stays on the entity and keeps waiting.
     * Returns true only when the whole stack was inserted.
     */
    private boolean tryInsert(TransportedItem t, World world, BlockKey target) {
        Block block = world.getBlockAt(target.x(), target.y(), target.z());
        if (!(block.getState(false) instanceof InventoryHolder holder)) {
            return false;
        }
        Inventory inv = holder.getInventory();
        if (!ACCEPTED.contains(inv.getType())) {
            return false;
        }
        ItemStack stack = t.entity.getItemStack();
        int before = stack.getAmount();
        Map<Integer, ItemStack> leftover = inv.addItem(stack.clone());
        if (leftover.isEmpty()) {
            return true;
        }
        int remaining = 0;
        for (ItemStack s : leftover.values()) {
            remaining += s.getAmount();
        }
        if (remaining < before) { // partial insertion - keep the rest in transport
            ItemStack rest = stack.clone();
            rest.setAmount(remaining);
            t.entity.setItemStack(rest);
        }
        return false;
    }
}

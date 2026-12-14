package com.createcraft.funnel;

import com.createcraft.CreateCraftPlugin;
import com.createcraft.conveyor.BlockKey;
import com.createcraft.conveyor.ChunkKey;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Registry of all funnels in loaded chunks. A funnel is a vanilla hopper that was placed from a Funnel item.
 * Like belts, funnels are stored in their chunk's PersistentDataContainer and loaded/dropped with the chunk.
 */
public final class FunnelManager {

    private final CreateCraftPlugin plugin;
    private final NamespacedKey storeKey;
    private final Set<BlockKey> funnels = new HashSet<>();
    private final Map<ChunkKey, Set<BlockKey>> byChunk = new HashMap<>();

    /** Cached copy for the controller's tick, rebuilt only when the registry changed. */
    private List<BlockKey> snapshot = List.of();
    private boolean dirty = true;

    public FunnelManager(CreateCraftPlugin plugin) {
        this.plugin = plugin;
        this.storeKey = new NamespacedKey(plugin, "funnels");
    }

    public boolean isFunnel(BlockKey key) {
        return funnels.contains(key);
    }

    public int count() {
        return funnels.size();
    }

    public List<BlockKey> snapshot() {
        if (dirty) {
            snapshot = List.copyOf(funnels);
            dirty = false;
        }
        return snapshot;
    }

    public void register(Block block) {
        BlockKey key = BlockKey.of(block);
        add(key);
        save(key.chunk());
    }

    public boolean unregister(BlockKey key) {
        if (!funnels.remove(key)) {
            return false;
        }
        dirty = true;
        ChunkKey ck = key.chunk();
        Set<BlockKey> set = byChunk.get(ck);
        if (set != null) {
            set.remove(key);
            if (set.isEmpty()) {
                byChunk.remove(ck);
            }
        }
        save(ck);
        return true;
    }

    private void add(BlockKey key) {
        funnels.add(key);
        byChunk.computeIfAbsent(key.chunk(), k -> new HashSet<>()).add(key);
        dirty = true;
    }

    private void save(ChunkKey ck) {
        World world = Bukkit.getWorld(ck.world());
        if (world == null || !world.isChunkLoaded(ck.x(), ck.z())) {
            return;
        }
        PersistentDataContainer pdc = world.getChunkAt(ck.x(), ck.z()).getPersistentDataContainer();
        Set<BlockKey> set = byChunk.get(ck);
        if (set == null || set.isEmpty()) {
            pdc.remove(storeKey);
            return;
        }
        StringBuilder sb = new StringBuilder(set.size() * 14);
        for (BlockKey k : set) {
            sb.append(k.x()).append(',').append(k.y()).append(',').append(k.z()).append(';');
        }
        pdc.set(storeKey, PersistentDataType.STRING, sb.toString());
    }

    /** Loads the funnels stored in a chunk. Entries whose block is no longer a hopper are discarded. */
    public void loadChunk(Chunk chunk) {
        String data = chunk.getPersistentDataContainer().get(storeKey, PersistentDataType.STRING);
        if (data == null || data.isEmpty()) {
            return;
        }
        ChunkKey ck = ChunkKey.of(chunk);
        World world = chunk.getWorld();
        boolean dirtyChunk = false;
        for (String part : data.split(";")) {
            if (part.isBlank()) {
                continue;
            }
            try {
                String[] f = part.split(",");
                int x = Integer.parseInt(f[0]);
                int y = Integer.parseInt(f[1]);
                int z = Integer.parseInt(f[2]);
                boolean inside = (x >> 4) == ck.x() && (z >> 4) == ck.z();
                if (!inside || world.getBlockAt(x, y, z).getType() != Material.HOPPER) {
                    dirtyChunk = true;
                    continue;
                }
                add(new BlockKey(world.getUID(), x, y, z));
            } catch (RuntimeException ex) {
                dirtyChunk = true;
                plugin.getLogger().warning("Ignoring corrupt funnel entry '" + part + "' in chunk "
                        + ck.x() + "," + ck.z() + ": " + ex.getMessage());
            }
        }
        if (dirtyChunk) {
            save(ck);
        }
    }

    /** Drops a chunk's funnels from memory. Their data stays stored in the chunk itself. */
    public void unloadChunk(Chunk chunk) {
        Set<BlockKey> set = byChunk.remove(ChunkKey.of(chunk));
        if (set != null) {
            funnels.removeAll(set);
            dirty = true;
        }
    }
}

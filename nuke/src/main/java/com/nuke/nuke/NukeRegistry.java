package com.nuke.nuke;

import com.nuke.NukePlugin;
import com.nuke.world.BlockKey;
import com.nuke.world.ChunkKey;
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
import java.util.Map;
import java.util.Set;

/**
 * Which TNT blocks are really Nukes. A Nuke is a TNT block placed from a Nuke item; it is stored in its chunk's
 * PersistentDataContainer, so it survives restarts, and loaded/dropped together with the chunk.
 */
public final class NukeRegistry {

    private final NukePlugin plugin;
    private final NamespacedKey storeKey;
    private final Set<BlockKey> nukes = new HashSet<>();
    private final Map<ChunkKey, Set<BlockKey>> byChunk = new HashMap<>();

    public NukeRegistry(NukePlugin plugin) {
        this.plugin = plugin;
        this.storeKey = new NamespacedKey(plugin, "nukes");
    }

    public boolean isNuke(BlockKey key) {
        return nukes.contains(key);
    }

    public int count() {
        return nukes.size();
    }

    public void register(Block block) {
        BlockKey key = BlockKey.of(block);
        add(key);
        save(key.chunk());
    }

    public boolean unregister(BlockKey key) {
        if (!nukes.remove(key)) {
            return false;
        }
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
        nukes.add(key);
        byChunk.computeIfAbsent(key.chunk(), k -> new HashSet<>()).add(key);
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

    /** Loads a chunk's nukes. Entries whose block is no longer TNT are discarded. */
    public void loadChunk(Chunk chunk) {
        String data = chunk.getPersistentDataContainer().get(storeKey, PersistentDataType.STRING);
        if (data == null || data.isEmpty()) {
            return;
        }
        ChunkKey ck = ChunkKey.of(chunk);
        World world = chunk.getWorld();
        boolean dirty = false;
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
                if (!inside || world.getBlockAt(x, y, z).getType() != Material.TNT) {
                    dirty = true;
                    continue;
                }
                add(new BlockKey(world.getUID(), x, y, z));
            } catch (RuntimeException ex) {
                dirty = true;
                plugin.getLogger().warning("Ignoring corrupt nuke entry '" + part + "': " + ex.getMessage());
            }
        }
        if (dirty) {
            save(ck);
        }
    }

    public void unloadChunk(Chunk chunk) {
        Set<BlockKey> set = byChunk.remove(ChunkKey.of(chunk));
        if (set != null) {
            nukes.removeAll(set);
        }
    }
}

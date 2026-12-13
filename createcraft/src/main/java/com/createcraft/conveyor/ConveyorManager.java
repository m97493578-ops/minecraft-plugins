package com.createcraft.conveyor;

import com.createcraft.CreateCraftPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Registry of all belts in loaded chunks.
 *
 * <p>Persistence: each chunk stores its own belts in the chunk's PersistentDataContainer, so
 * data lives and dies with the chunk (no separate files, no cleanup problems, no leaks).
 * Belts are loaded on ChunkLoadEvent and dropped from memory on ChunkUnloadEvent.</p>
 */
public final class ConveyorManager {

    private final CreateCraftPlugin plugin;
    private final NamespacedKey storeKey;
    private final Map<BlockKey, Conveyor> belts = new HashMap<>();
    private final Map<ChunkKey, Set<BlockKey>> byChunk = new HashMap<>();

    public ConveyorManager(CreateCraftPlugin plugin) {
        this.plugin = plugin;
        this.storeKey = new NamespacedKey(plugin, "belts");
    }

    public Conveyor get(BlockKey key) {
        return belts.get(key);
    }

    public boolean isConveyor(Block block) {
        return belts.containsKey(BlockKey.of(block));
    }

    public int count() {
        return belts.size();
    }

    /** Registers a belt for a block that was just placed. */
    public Conveyor register(Block block, BlockFace direction) {
        BlockKey key = BlockKey.of(block);
        Conveyor conveyor = new Conveyor(key, direction, false);
        add(conveyor);
        save(key.chunk());
        return conveyor;
    }

    /** Removes a belt from the registry. Returns false when no belt was registered there. */
    public boolean unregister(BlockKey key) {
        Conveyor removed = belts.remove(key);
        if (removed == null) {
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

    /** Persists a belt after its direction or mode changed. */
    public void save(Conveyor conveyor) {
        save(conveyor.key().chunk());
    }

    private void add(Conveyor conveyor) {
        belts.put(conveyor.key(), conveyor);
        byChunk.computeIfAbsent(conveyor.key().chunk(), k -> new HashSet<>()).add(conveyor.key());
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
        StringBuilder sb = new StringBuilder(set.size() * 20);
        for (BlockKey key : set) {
            Conveyor c = belts.get(key);
            if (c == null) {
                continue;
            }
            sb.append(key.x()).append(',').append(key.y()).append(',').append(key.z()).append(',')
                    .append(c.direction().name()).append(',').append(c.manual() ? 1 : 0).append(';');
        }
        pdc.set(storeKey, PersistentDataType.STRING, sb.toString());
    }

    /** Loads the belts stored in a chunk. Entries that no longer match a belt block are discarded. */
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
                BlockFace dir = BlockFace.valueOf(f[3]);
                boolean manual = f.length > 4 && f[4].equals("1");
                boolean inside = (x >> 4) == ck.x() && (z >> 4) == ck.z();
                boolean cardinal = dir == BlockFace.NORTH || dir == BlockFace.EAST
                        || dir == BlockFace.SOUTH || dir == BlockFace.WEST;
                if (!inside || !cardinal || world.getBlockAt(x, y, z).getType() != Conveyor.BLOCK_MATERIAL) {
                    dirty = true;
                    continue;
                }
                add(new Conveyor(new BlockKey(world.getUID(), x, y, z), dir, manual));
            } catch (RuntimeException ex) {
                dirty = true;
                plugin.getLogger().warning("Ignoring corrupt belt entry '" + part + "' in chunk "
                        + ck.x() + "," + ck.z() + ": " + ex.getMessage());
            }
        }
        if (dirty) {
            save(ck);
        }
    }

    /** Drops a chunk's belts from memory. Their data stays stored in the chunk itself. */
    public void unloadChunk(Chunk chunk) {
        Set<BlockKey> set = byChunk.remove(ChunkKey.of(chunk));
        if (set != null) {
            for (BlockKey key : set) {
                belts.remove(key);
            }
        }
    }
}

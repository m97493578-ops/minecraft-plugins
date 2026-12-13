package com.createcraft.conveyor;

import org.bukkit.Chunk;

import java.util.UUID;

/** Immutable, hashable identity of a chunk in a world. */
public record ChunkKey(UUID world, int x, int z) {

    public static ChunkKey of(Chunk chunk) {
        return new ChunkKey(chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
    }
}

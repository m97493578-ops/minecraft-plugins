package com.nuke.world;

import org.bukkit.block.Block;

import java.util.UUID;

/** Immutable, hashable identity of a block position in a world. */
public record BlockKey(UUID world, int x, int y, int z) {

    public static BlockKey of(Block block) {
        return new BlockKey(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }

    public ChunkKey chunk() {
        return new ChunkKey(world, x >> 4, z >> 4);
    }
}

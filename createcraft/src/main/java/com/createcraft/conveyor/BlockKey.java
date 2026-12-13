package com.createcraft.conveyor;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

import java.util.UUID;

/** Immutable, hashable identity of a block position in a world. */
public record BlockKey(UUID world, int x, int y, int z) {

    public static BlockKey of(Block block) {
        return new BlockKey(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }

    public BlockKey relative(BlockFace face) {
        return new BlockKey(world, x + face.getModX(), y + face.getModY(), z + face.getModZ());
    }

    public ChunkKey chunk() {
        return new ChunkKey(world, x >> 4, z >> 4);
    }
}

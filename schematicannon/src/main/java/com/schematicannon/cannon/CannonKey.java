package com.schematicannon.cannon;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.UUID;

/** Identity of one cannon: the world position of its Dispenser. */
public record CannonKey(UUID world, int x, int y, int z) {

    public static CannonKey of(Block block) {
        return new CannonKey(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }

    /** The Dispenser block, or null when its world is not loaded. */
    public Block block() {
        World w = Bukkit.getWorld(world);
        return w == null ? null : w.getBlockAt(x, y, z);
    }
}

package com.createcraft.util;

import org.bukkit.block.BlockFace;

/** Horizontal direction helpers. Belts only ever face NORTH, EAST, SOUTH or WEST. */
public final class Dirs {

    private Dirs() {
    }

    /** Converts a Minecraft yaw (0 = south, 90 = west, 180 = north, 270 = east) to a cardinal face. */
    public static BlockFace fromYaw(float yaw) {
        float y = ((yaw % 360f) + 360f) % 360f;
        if (y >= 315f || y < 45f) {
            return BlockFace.SOUTH;
        } else if (y < 135f) {
            return BlockFace.WEST;
        } else if (y < 225f) {
            return BlockFace.NORTH;
        }
        return BlockFace.EAST;
    }

    public static BlockFace rotateClockwise(BlockFace face) {
        return switch (face) {
            case NORTH -> BlockFace.EAST;
            case EAST -> BlockFace.SOUTH;
            case SOUTH -> BlockFace.WEST;
            case WEST -> BlockFace.NORTH;
            default -> throw new IllegalArgumentException("Not a horizontal cardinal face: " + face);
        };
    }

    public static boolean isCardinal(BlockFace face) {
        return face == BlockFace.NORTH || face == BlockFace.EAST
                || face == BlockFace.SOUTH || face == BlockFace.WEST;
    }
}

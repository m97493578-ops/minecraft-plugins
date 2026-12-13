package com.schematicannon.schematic;

/**
 * A schematic read from disk, still as plain Java data (block-state strings and int arrays).
 * Built off the main thread, so it contains no Bukkit objects. Only non-air blocks are stored,
 * ordered by Y ascending (then X, then Z), with coordinates relative to the minimum corner.
 */
final class RawSchematic {

    final int sizeX;
    final int sizeY;
    final int sizeZ;
    final int count;
    final int[] x;
    final int[] y;
    final int[] z;
    final int[] pal;
    final String[] palette;

    RawSchematic(int sizeX, int sizeY, int sizeZ, int count, int[] x, int[] y, int[] z, int[] pal, String[] palette) {
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.count = count;
        this.x = x;
        this.y = y;
        this.z = z;
        this.pal = pal;
        this.palette = palette;
    }
}

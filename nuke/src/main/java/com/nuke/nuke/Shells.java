package com.nuke.nuke;

/**
 * Pre-computed sphere of block offsets, grouped into rings by distance from the centre (ring 0 = the centre,
 * ring N = distance N up to N+1). The blast removes ring after ring, so the crater grows outward like a fireball.
 * Offsets are packed into one int each (8 bits per axis), which is why the radius is capped at 100.
 */
public final class Shells {

    public static final int MAX_RADIUS = 100;

    private static int cachedRadius = -1;
    private static int[][] cached;

    private Shells() {
    }

    /** Cached for the most recently requested radius. Safe to call from any thread. */
    public static synchronized int[][] get(int radius) {
        if (cached == null || cachedRadius != radius) {
            cached = build(radius);
            cachedRadius = radius;
        }
        return cached;
    }

    public static int[][] build(int radius) {
        if (radius < 0 || radius > MAX_RADIUS) {
            throw new IllegalArgumentException("radius must be 0-" + MAX_RADIUS);
        }
        long max2 = (long) radius * radius;
        int[] counts = new int[radius + 1];
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    long d2 = (long) dx * dx + (long) dy * dy + (long) dz * dz;
                    if (d2 <= max2) {
                        counts[(int) Math.sqrt(d2)]++;
                    }
                }
            }
        }
        int[][] rings = new int[radius + 1][];
        for (int i = 0; i <= radius; i++) {
            rings[i] = new int[counts[i]];
        }
        int[] fill = new int[radius + 1];
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    long d2 = (long) dx * dx + (long) dy * dy + (long) dz * dz;
                    if (d2 <= max2) {
                        int ring = (int) Math.sqrt(d2);
                        rings[ring][fill[ring]++] = pack(dx, dy, dz);
                    }
                }
            }
        }
        return rings;
    }

    public static int pack(int dx, int dy, int dz) {
        return ((dx + 128) << 16) | ((dy + 128) << 8) | (dz + 128);
    }

    public static int dx(int packed) {
        return ((packed >> 16) & 0xFF) - 128;
    }

    public static int dy(int packed) {
        return ((packed >> 8) & 0xFF) - 128;
    }

    public static int dz(int packed) {
        return (packed & 0xFF) - 128;
    }
}

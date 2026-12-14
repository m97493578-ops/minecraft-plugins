package com.createcraft.config;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.logging.Logger;

/** Validated, immutable snapshot of config.yml. Bad values are clamped or defaulted, never fatal. */
public record CCConfig(
        double speedBlocksPerSecond,
        double itemSpacing,
        double surfaceOffset,
        double maxDistance,
        int maxItemsPerBelt,
        int inventoryRetryTicks,
        int maxTrackedItems,
        boolean debug,
        boolean recipesEnabled,
        int alloyAmount,
        int beltAmount,
        boolean catchDrops,
        int funnelIntervalTicks,
        int funnelMaxDrop) {

    public double speedPerTick() {
        return speedBlocksPerSecond / 20.0;
    }

    public static CCConfig load(FileConfiguration c, Logger log) {
        return new CCConfig(
                num(c, log, "conveyor.speed", 2.0, 0.2, 20.0),
                num(c, log, "transport.item-spacing", 0.35, 0.26, 1.0),
                num(c, log, "transport.surface-offset", 0.02, 0.0, 0.3),
                num(c, log, "transport.max-distance", 512.0, 16.0, 100_000.0),
                (int) num(c, log, "transport.max-items-per-belt", 3, 1, 8),
                (int) num(c, log, "transport.inventory-retry-ticks", 8, 1, 100),
                (int) num(c, log, "performance.max-tracked-items", 2000, 1, 100_000),
                c.getBoolean("debug", false),
                c.getBoolean("recipes.enabled", true),
                (int) num(c, log, "recipes.andesite-alloy-amount", 4, 1, 16),
                (int) num(c, log, "recipes.belt-amount", 6, 1, 64),
                c.getBoolean("transport.catch-drops", true),
                (int) num(c, log, "funnel.interval-ticks", 8, 1, 100),
                (int) num(c, log, "funnel.max-drop", 4, 2, 8));
    }

    private static double num(FileConfiguration c, Logger log, String path, double def, double min, double max) {
        Object raw = c.get(path);
        if (raw == null) {
            return def;
        }
        if (!(raw instanceof Number n)) {
            log.warning("Config '" + path + "' must be a number (got '" + raw + "'); using default " + def);
            return def;
        }
        double v = n.doubleValue();
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            log.warning("Config '" + path + "' is not a finite number; using default " + def);
            return def;
        }
        if (v < min || v > max) {
            double clamped = Math.max(min, Math.min(max, v));
            log.warning("Config '" + path + "' = " + v + " is outside " + min + " - " + max + "; using " + clamped);
            return clamped;
        }
        return v;
    }
}

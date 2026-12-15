package com.nuke;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.logging.Logger;

/** Validated, immutable snapshot of config.yml. Bad values are clamped or defaulted, never fatal. */
public record NukeConfig(
        int fuseSeconds,
        int radius,
        int blocksPerTick,
        boolean breakBlocks,
        boolean damageEntities,
        int maxDamage,
        int warnRadius,
        int maxActive,
        boolean recipesEnabled,
        boolean debug) {

    public int fuseTicks() {
        return fuseSeconds * 20;
    }

    public static NukeConfig load(FileConfiguration c, Logger log) {
        return new NukeConfig(
                num(c, log, "fuse-seconds", 10, 1, 120),
                num(c, log, "radius", 30, 5, 100),
                num(c, log, "blocks-per-tick", 6000, 100, 100_000),
                c.getBoolean("break-blocks", true),
                c.getBoolean("damage-entities", true),
                num(c, log, "max-damage", 100, 1, 1000),
                num(c, log, "warn-radius", 300, 16, 5000),
                num(c, log, "max-active-nukes", 2, 1, 10),
                c.getBoolean("recipes.enabled", true),
                c.getBoolean("debug", false));
    }

    private static int num(FileConfiguration c, Logger log, String path, int def, int min, int max) {
        Object raw = c.get(path);
        if (raw == null) {
            return def;
        }
        if (!(raw instanceof Number n)) {
            log.warning("Config '" + path + "' must be a whole number (got '" + raw + "'); using " + def);
            return def;
        }
        double d = n.doubleValue();
        if (Double.isNaN(d) || Double.isInfinite(d)) {
            log.warning("Config '" + path + "' is not a finite number; using " + def);
            return def;
        }
        long v = Math.round(d);
        if (v < min || v > max) {
            int clamped = (int) Math.max(min, Math.min(max, v));
            log.warning("Config '" + path + "' = " + v + " is outside " + min + " - " + max + "; using " + clamped);
            return clamped;
        }
        return (int) v;
    }
}

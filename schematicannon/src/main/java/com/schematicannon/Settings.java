package com.schematicannon;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.logging.Logger;

/** Validated, immutable snapshot of config.yml. Bad values are clamped or defaulted, never fatal. */
public record Settings(
        String schematicFolder,
        int ticksPerBlock,
        int blocksPerGunpowder,
        int offsetX,
        int offsetY,
        int offsetZ,
        int maxActiveCannons,
        int maxSkipPerTick,
        int maxVolume) {

    public static Settings load(FileConfiguration c, Logger log) {
        String folder = c.getString("schematic-folder", "FastAsyncWorldEdit/schematics");
        if (folder == null || folder.isBlank()) {
            log.warning("Config 'schematic-folder' is empty; using FastAsyncWorldEdit/schematics");
            folder = "FastAsyncWorldEdit/schematics";
        }
        return new Settings(
                folder,
                num(c, log, "cannon.ticks-per-block", 4, 1, 40),
                num(c, log, "cannon.blocks-per-gunpowder", 10, 1, 1000),
                num(c, log, "cannon.offset-x", 3, -128, 128),
                num(c, log, "cannon.offset-y", 0, -128, 128),
                num(c, log, "cannon.offset-z", -3, -128, 128),
                num(c, log, "cannon.max-active-cannons", 10, 1, 1000),
                num(c, log, "cannon.max-skip-per-tick", 2000, 100, 100_000),
                num(c, log, "max-schematic-volume", 4_000_000, 1000, 50_000_000));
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

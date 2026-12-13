package com.schematicannon.cannon;

import com.schematicannon.schematic.LoadedSchematic;
import org.bukkit.scheduler.BukkitTask;

import java.util.UUID;

/** State of one cannon: which schematic, how far along it is, and whether its task is running. */
final class CannonJob {

    final CannonKey key;
    final String schemName;
    final LoadedSchematic schem;
    final int baseX;
    final int baseY;
    final int baseZ;

    UUID owner;
    /** Index of the next block to look at. */
    int index;
    /** Blocks that may still be placed before another Gunpowder must be consumed. */
    int fuelLeft;
    int placed;
    BukkitTask task;

    CannonJob(CannonKey key, String schemName, LoadedSchematic schem, UUID owner, int baseX, int baseY, int baseZ) {
        this.key = key;
        this.schemName = schemName;
        this.schem = schem;
        this.owner = owner;
        this.baseX = baseX;
        this.baseY = baseY;
        this.baseZ = baseZ;
    }

    boolean running() {
        return task != null && !task.isCancelled();
    }
}

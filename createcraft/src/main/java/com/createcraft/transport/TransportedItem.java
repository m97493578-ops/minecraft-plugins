package com.createcraft.transport;

import com.createcraft.conveyor.BlockKey;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;

/** Mutable per-item transport state. Only ever touched from the main server thread. */
final class TransportedItem {

    final Item entity;
    BlockKey beltKey;
    BlockFace dir;

    /** Position cached at the start of each controller tick. */
    double x;
    double y;
    double z;

    /** Total blocks travelled, used for the max-distance limit. */
    double distance;
    /** Ticks since registration; drives the periodic belt-block validation. */
    int ticks;
    /** Ticks waited at a belt end before the next container insertion attempt. */
    int waitTicks;
    /** True when a non-zero velocity was last sent, so a stop is sent exactly once. */
    boolean moving;

    TransportedItem(Item entity, BlockKey beltKey, BlockFace dir) {
        this.entity = entity;
        this.beltKey = beltKey;
        this.dir = dir;
    }
}

package com.createcraft.conveyor;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

/** One registered belt block. Only blocks registered here are treated as machinery. */
public final class Conveyor {

    /** Vanilla placeholder block used for belts at this development stage. */
    public static final Material BLOCK_MATERIAL = Material.GRAY_CONCRETE;

    private final BlockKey key;
    private BlockFace direction;
    private boolean manual;

    public Conveyor(BlockKey key, BlockFace direction, boolean manual) {
        this.key = key;
        this.direction = direction;
        this.manual = manual;
    }

    public BlockKey key() {
        return key;
    }

    public BlockFace direction() {
        return direction;
    }

    public void setDirection(BlockFace direction) {
        this.direction = direction;
    }

    /** Manual mode is stored and toggled only; it is reserved for future junction routing. */
    public boolean manual() {
        return manual;
    }

    public void setManual(boolean manual) {
        this.manual = manual;
    }
}

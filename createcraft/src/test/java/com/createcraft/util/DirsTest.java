package com.createcraft.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

class DirsTest {

    @Test
    void yawMapsToCardinalFaces() {
        assertEquals(BlockFace.SOUTH, Dirs.fromYaw(0f));
        assertEquals(BlockFace.WEST, Dirs.fromYaw(90f));
        assertEquals(BlockFace.NORTH, Dirs.fromYaw(180f));
        assertEquals(BlockFace.EAST, Dirs.fromYaw(270f));
        assertEquals(BlockFace.EAST, Dirs.fromYaw(-90f));
        assertEquals(BlockFace.SOUTH, Dirs.fromYaw(-30f));
        assertEquals(BlockFace.SOUTH, Dirs.fromYaw(720f));
    }

    @Test
    void rotationCyclesInFourSteps() {
        BlockFace f = BlockFace.NORTH;
        for (int i = 0; i < 4; i++) {
            f = Dirs.rotateClockwise(f);
        }
        assertEquals(BlockFace.NORTH, f);
        assertEquals(BlockFace.EAST, Dirs.rotateClockwise(BlockFace.NORTH));
    }

    @Test
    void rotationRejectsNonCardinal() {
        assertThrows(IllegalArgumentException.class, () -> Dirs.rotateClockwise(BlockFace.UP));
    }
}

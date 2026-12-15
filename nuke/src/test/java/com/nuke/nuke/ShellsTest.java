package com.nuke.nuke;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ShellsTest {

    @Test
    void ringsCoverTheWholeSphere() {
        int r = 6;
        long expected = 0;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + y * y + z * z <= r * r) {
                        expected++;
                    }
                }
            }
        }
        long total = 0;
        for (int[] ring : Shells.build(r)) {
            total += ring.length;
        }
        assertEquals(expected, total);
    }

    @Test
    void ringZeroIsTheCentreAndRingsMatchTheirDistance() {
        int[][] rings = Shells.build(5);
        assertEquals(1, rings[0].length);
        assertEquals(0, Shells.dx(rings[0][0]) + Shells.dy(rings[0][0]) + Shells.dz(rings[0][0]));
        for (int i = 0; i < rings.length; i++) {
            for (int p : rings[i]) {
                int dx = Shells.dx(p);
                int dy = Shells.dy(p);
                int dz = Shells.dz(p);
                assertEquals(i, (int) Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
        }
    }

    @Test
    void packingRoundTripsAndRadiusIsLimited() {
        int p = Shells.pack(-100, 100, -37);
        assertEquals(-100, Shells.dx(p));
        assertEquals(100, Shells.dy(p));
        assertEquals(-37, Shells.dz(p));
        assertThrows(IllegalArgumentException.class, () -> Shells.build(101));
    }
}

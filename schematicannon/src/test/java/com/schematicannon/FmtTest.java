package com.schematicannon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FmtTest {

    @Test
    void prettyNames() {
        assertEquals("Oak Stairs", Fmt.pretty("OAK_STAIRS"));
        assertEquals("Stone", Fmt.pretty("STONE"));
        assertEquals("Polished Blackstone Brick Slab", Fmt.pretty("POLISHED_BLACKSTONE_BRICK_SLAB"));
    }

    @Test
    void stacksAndRemainder() {
        assertEquals("3 stacks + 12", Fmt.amount(204, 64));
        assertEquals("2 stacks", Fmt.amount(128, 64));
        assertEquals("1 stack", Fmt.amount(64, 64));
        assertEquals("12 items", Fmt.amount(12, 64));
        assertEquals("1 item", Fmt.amount(1, 64));
        assertEquals("1 stack + 4", Fmt.amount(20, 16));
        assertEquals("5 items", Fmt.amount(5, 1));
    }

    @Test
    void pageCount() {
        assertEquals(1, Fmt.pages(0, 10));
        assertEquals(1, Fmt.pages(10, 10));
        assertEquals(2, Fmt.pages(11, 10));
        assertEquals(3, Fmt.pages(25, 10));
    }

    @Test
    void sliceNeverThrows() {
        List<Integer> list = new ArrayList<>();
        for (int i = 1; i <= 25; i++) {
            list.add(i);
        }
        assertEquals(10, Fmt.slice(list, 1, 10).size());
        assertEquals(5, Fmt.slice(list, 3, 10).size());
        assertEquals(1, Fmt.slice(list, 3, 10).get(0) - 20);
        assertTrue(Fmt.slice(list, 9, 10).isEmpty());
        assertTrue(Fmt.slice(list, 0, 10).size() <= 10);
        assertTrue(Fmt.slice(list, -4, 10).size() <= 10);
    }
}

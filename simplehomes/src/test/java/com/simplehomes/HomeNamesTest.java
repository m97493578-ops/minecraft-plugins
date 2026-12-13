package com.simplehomes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HomeNamesTest {

    @Test
    void acceptsAndLowercasesNormalNames() {
        assertEquals("base", HomeNames.normalize("Base"));
        assertEquals("farm_2", HomeNames.normalize("farm_2"));
        assertEquals("a-b", HomeNames.normalize("A-B"));
    }

    @Test
    void rejectsBadNames() {
        assertNull(HomeNames.normalize(null));
        assertNull(HomeNames.normalize(""));
        assertNull(HomeNames.normalize("has space"));
        assertNull(HomeNames.normalize("dot.name"));
        assertNull(HomeNames.normalize("12345678901234567")); // 17 chars
    }

    @Test
    void rejectsReservedWords() {
        assertNull(HomeNames.normalize("set"));
        assertNull(HomeNames.normalize("LIST"));
        assertTrue(HomeNames.isReserved("Delete"));
        assertFalse(HomeNames.isReserved("home"));
    }

    @Test
    void defaultNameIsValid() {
        assertEquals("home", HomeNames.normalize(HomeNames.DEFAULT));
    }
}

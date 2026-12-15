package com.nuke.recipes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StepsTest {

    @Test
    void hasNineteenStepsEndingInTheNuke() {
        assertEquals(19, Steps.ALL.size());
        assertTrue(Steps.nuke().isNuke());
        assertEquals(19, Steps.nuke().number());
    }

    @Test
    void idsAreUniqueAndNumbersSequential() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < Steps.ALL.size(); i++) {
            assertEquals(i + 1, Steps.ALL.get(i).number());
            assertTrue(ids.add(Steps.ALL.get(i).id()));
        }
    }

    @Test
    void everyShapeIsAValidCraftingGrid() {
        for (Step s : Steps.ALL) {
            assertTrue(s.shape().size() >= 1 && s.shape().size() <= 3, s.id());
            int width = s.shape().get(0).length();
            assertTrue(width >= 1 && width <= 3, s.id());
            Set<Character> used = new HashSet<>();
            for (String row : s.shape()) {
                assertEquals(width, row.length(), s.id() + " rows must be equal length");
                for (char ch : row.toCharArray()) {
                    if (ch != ' ') {
                        used.add(ch);
                    }
                }
            }
            assertEquals(s.legend().keySet(), used, s.id() + " legend must match the grid");
            assertTrue(s.output() >= 1 && s.output() <= 64, s.id());
        }
    }

    @Test
    void referencesOnlyPointAtEarlierSteps() {
        for (Step s : Steps.ALL) {
            for (String spec : s.legend().values()) {
                if (spec.startsWith("@")) {
                    Step ref = Steps.byId(spec.substring(1));
                    assertNotNull(ref, spec);
                    assertTrue(ref.number() < s.number(), s.id() + " uses a later step " + spec);
                }
            }
        }
    }

    @Test
    void everyIntermediateFeedsTheNuke() {
        Set<String> reachable = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>(List.of(Steps.NUKE_ID));
        while (!queue.isEmpty()) {
            Step s = Steps.byId(queue.poll());
            for (String spec : s.legend().values()) {
                if (spec.startsWith("@") && reachable.add(spec.substring(1))) {
                    queue.add(spec.substring(1));
                }
            }
        }
        assertEquals(18, reachable.size());
        for (Step s : Steps.ALL) {
            if (!s.isNuke()) {
                assertFalse(Steps.usedIn(s.id()).isEmpty(), s.id() + " is never used");
            }
        }
    }

    @Test
    void lookupsWork() {
        assertEquals("Steel Plate", Steps.byId("STEEL_PLATE").name());
        assertEquals("Lead Lining", Steps.byNumber(1).name());
        assertEquals(null, Steps.byNumber(0));
        assertEquals(null, Steps.byNumber(20));
        assertEquals("TNT", Steps.pretty("TNT"));
        assertEquals("Iron Ingot", Steps.pretty("IRON_INGOT"));
    }
}

package com.nuke.recipes;

import java.util.List;
import java.util.Map;

/**
 * One step of the crafting chain. Pure data (no server types) so it can be unit tested.
 *
 * @param number 1-based position in the chain
 * @param id     stable identifier (also stored in the item's PersistentDataContainer)
 * @param base   name of the vanilla material the item is built on
 * @param output how many items one craft produces
 * @param shape  crafting grid rows (all the same length, 1-3 wide, 1-3 rows, space = empty)
 * @param legend grid character to ingredient: a vanilla material name, or "@id" for an earlier step's item
 */
public record Step(int number, String id, String name, String base, int output,
                   List<String> shape, Map<Character, String> legend) {

    public boolean isNuke() {
        return id.equals(Steps.NUKE_ID);
    }
}

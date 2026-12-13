package com.schematicannon.schematic;

import org.bukkit.Material;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Candle;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.SeaPickle;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Snow;
import org.bukkit.block.data.type.TurtleEgg;

import java.util.Map;
import java.util.Set;

/**
 * Maps a placed block to the survival item that pays for it, and says how many of that item it costs.
 * Names are looked up as strings so a renamed constant in a future Minecraft version cannot break compilation.
 */
final class BlockItems {

    /** Blocks that cannot be built from an item (fluids, fire, portals, piston arms). They are skipped. */
    private static final Set<String> UNPLACEABLE = Set.of(
            "PISTON_HEAD", "MOVING_PISTON", "FIRE", "SOUL_FIRE", "NETHER_PORTAL", "END_PORTAL",
            "END_GATEWAY", "WATER", "LAVA", "BUBBLE_COLUMN", "FROSTED_ICE", "POWDER_SNOW");

    /** Blocks whose item has a different name. */
    private static final Map<String, String> ITEM_NAME = Map.ofEntries(
            Map.entry("REDSTONE_WIRE", "REDSTONE"),
            Map.entry("TRIPWIRE", "STRING"),
            Map.entry("WHEAT", "WHEAT_SEEDS"),
            Map.entry("CARROTS", "CARROT"),
            Map.entry("POTATOES", "POTATO"),
            Map.entry("BEETROOTS", "BEETROOT_SEEDS"),
            Map.entry("MELON_STEM", "MELON_SEEDS"),
            Map.entry("ATTACHED_MELON_STEM", "MELON_SEEDS"),
            Map.entry("PUMPKIN_STEM", "PUMPKIN_SEEDS"),
            Map.entry("ATTACHED_PUMPKIN_STEM", "PUMPKIN_SEEDS"),
            Map.entry("COCOA", "COCOA_BEANS"),
            Map.entry("SWEET_BERRY_BUSH", "SWEET_BERRIES"),
            Map.entry("KELP_PLANT", "KELP"),
            Map.entry("TALL_SEAGRASS", "SEAGRASS"),
            Map.entry("BAMBOO_SAPLING", "BAMBOO"),
            Map.entry("CAVE_VINES", "GLOW_BERRIES"),
            Map.entry("CAVE_VINES_PLANT", "GLOW_BERRIES"),
            Map.entry("TWISTING_VINES_PLANT", "TWISTING_VINES"),
            Map.entry("WEEPING_VINES_PLANT", "WEEPING_VINES"),
            Map.entry("BIG_DRIPLEAF_STEM", "BIG_DRIPLEAF"),
            Map.entry("WATER_CAULDRON", "CAULDRON"),
            Map.entry("LAVA_CAULDRON", "CAULDRON"),
            Map.entry("POWDER_SNOW_CAULDRON", "CAULDRON"),
            Map.entry("PITCHER_CROP", "PITCHER_POD"),
            Map.entry("TORCHFLOWER_CROP", "TORCHFLOWER_SEEDS"));

    /** Two-block-tall plants: the upper half comes for free with the lower half. */
    private static final Set<String> TALL_PLANTS = Set.of(
            "TALL_GRASS", "LARGE_FERN", "SUNFLOWER", "LILAC", "ROSE_BUSH", "PEONY",
            "TALL_SEAGRASS", "PITCHER_PLANT");

    private BlockItems() {
    }

    /** The item that pays for this block, or null when the block cannot be built from an item. */
    static Material itemFor(BlockData data) {
        Material block = data.getMaterial();
        String name = block.name();
        if (UNPLACEABLE.contains(name)) {
            return null;
        }
        String mapped = ITEM_NAME.get(name);
        if (mapped != null) {
            Material item = Material.getMaterial(mapped);
            return item != null && item.isItem() ? item : null;
        }
        if (block.isItem()) {
            return block;
        }
        // Wall variants: OAK_WALL_SIGN -> OAK_SIGN, WALL_TORCH -> TORCH, TUBE_CORAL_WALL_FAN -> TUBE_CORAL_FAN ...
        String alt = name.startsWith("WALL_") ? name.substring(5) : name.replace("_WALL_", "_");
        Material item = Material.getMaterial(alt);
        return item != null && item.isItem() ? item : null;
    }

    /** How many of the item this block costs. 0 means it is free (the second half of a door, bed or tall plant). */
    static int quantity(BlockData data) {
        if (data instanceof Slab slab && slab.getType() == Slab.Type.DOUBLE) {
            return 2;
        }
        if (data instanceof Snow snow) {
            return Math.max(1, snow.getLayers());
        }
        if (data instanceof Candle candle) {
            return Math.max(1, candle.getCandles());
        }
        if (data instanceof SeaPickle pickle) {
            return Math.max(1, pickle.getPickles());
        }
        if (data instanceof TurtleEgg egg) {
            return Math.max(1, egg.getEggs());
        }
        if (data instanceof Door door && door.getHalf() == Bisected.Half.TOP) {
            return 0;
        }
        if (data instanceof Bed bed && bed.getPart() == Bed.Part.HEAD) {
            return 0;
        }
        if (data instanceof Bisected bisected && TALL_PLANTS.contains(data.getMaterial().name())
                && bisected.getHalf() == Bisected.Half.TOP) {
            return 0;
        }
        return 1;
    }
}

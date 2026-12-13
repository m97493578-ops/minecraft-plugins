package com.schematicannon.cannon;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Dispenser;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The storage a cannon draws from: its own Dispenser plus storage containers directly below and to the
 * North, South, East and West. A double chest is one inventory covering both halves.
 * Items are matched by base Material only.
 */
public final class Supply {

    private static final BlockFace[] SIDES = {
            BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    /** Only real storage is used - never furnace, brewing stand or other machine inventories. */
    private static final Set<InventoryType> STORAGE = EnumSet.of(
            InventoryType.CHEST, InventoryType.BARREL, InventoryType.SHULKER_BOX,
            InventoryType.HOPPER, InventoryType.DISPENSER, InventoryType.DROPPER);

    private Supply() {
    }

    /** The Dispenser's own inventory, or null when the block is not a Dispenser. */
    public static Inventory dispenserInventory(Block block) {
        BlockState state = block.getState(false);
        return state instanceof Dispenser d ? d.getInventory() : null;
    }

    /** The Dispenser first, then every adjacent storage container (each distinct inventory once). */
    public static List<Inventory> inventories(Block dispenser) {
        List<Inventory> out = new ArrayList<>(6);
        Set<String> seen = new HashSet<>();
        Inventory own = dispenserInventory(dispenser);
        if (own != null) {
            out.add(own);
            remember(seen, own, dispenser);
        }
        World world = dispenser.getWorld();
        for (BlockFace face : SIDES) {
            Block side = dispenser.getRelative(face);
            if (!world.isChunkLoaded(side.getX() >> 4, side.getZ() >> 4)) {
                continue;
            }
            BlockState state = side.getState(false);
            if (state instanceof Container container) {
                Inventory inv = container.getInventory();
                if (STORAGE.contains(inv.getType()) && remember(seen, inv, side)) {
                    out.add(inv);
                }
            }
        }
        return out;
    }

    private static boolean remember(Set<String> seen, Inventory inv, Block fallback) {
        Location loc = inv.getLocation();
        String key = loc != null
                ? loc.getX() + "," + loc.getY() + "," + loc.getZ()
                : fallback.getX() + "," + fallback.getY() + "," + fallback.getZ();
        return seen.add(key);
    }

    /** Total amount of a Material across the inventories. */
    public static int count(List<Inventory> inventories, Material material) {
        int total = 0;
        for (Inventory inv : inventories) {
            for (int i = 0; i < inv.getSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s != null && s.getType() == material) {
                    total += s.getAmount();
                }
            }
        }
        return total;
    }

    /** Everything stocked, by Material. */
    public static Map<Material, Integer> stock(List<Inventory> inventories) {
        Map<Material, Integer> out = new EnumMap<>(Material.class);
        for (Inventory inv : inventories) {
            for (int i = 0; i < inv.getSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s != null && !s.getType().isAir()) {
                    out.merge(s.getType(), s.getAmount(), Integer::sum);
                }
            }
        }
        return out;
    }

    /** Removes exactly {@code amount} of a Material. Returns false (having removed what it found) if there was not enough. */
    public static boolean remove(List<Inventory> inventories, Material material, int amount) {
        int remaining = amount;
        for (Inventory inv : inventories) {
            for (int i = 0; i < inv.getSize() && remaining > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (s == null || s.getType() != material) {
                    continue;
                }
                int take = Math.min(remaining, s.getAmount());
                if (take == s.getAmount()) {
                    inv.setItem(i, null);
                } else {
                    s.setAmount(s.getAmount() - take);
                    inv.setItem(i, s);
                }
                remaining -= take;
            }
            if (remaining <= 0) {
                return true;
            }
        }
        return remaining <= 0;
    }
}

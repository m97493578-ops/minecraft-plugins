package com.schematicannon.schematic;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A schematic ready for use: exact Bukkit {@link BlockData} for every block, plus the survival item
 * (base {@link Material}) each block costs. Only placeable blocks are kept, ordered bottom to top.
 */
public final class LoadedSchematic {

    private final String name;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final int unplaceable;

    private final int[] x;
    private final int[] y;
    private final int[] z;
    private final int[] pal;
    private final BlockData[] palData;
    private final Material[] palItem;
    private final int[] palQty;

    private final Map<Material, Integer> requirements;
    private final List<Map.Entry<Material, Integer>> sorted;

    private LoadedSchematic(String name, RawSchematic raw, int unplaceable, int[] x, int[] y, int[] z, int[] pal,
                            BlockData[] palData, Material[] palItem, int[] palQty,
                            Map<Material, Integer> requirements) {
        this.name = name;
        this.sizeX = raw.sizeX;
        this.sizeY = raw.sizeY;
        this.sizeZ = raw.sizeZ;
        this.unplaceable = unplaceable;
        this.x = x;
        this.y = y;
        this.z = z;
        this.pal = pal;
        this.palData = palData;
        this.palItem = palItem;
        this.palQty = palQty;
        this.requirements = Collections.unmodifiableMap(requirements);
        List<Map.Entry<Material, Integer>> list = new ArrayList<>(requirements.entrySet());
        list.sort(Comparator.<Map.Entry<Material, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparing(e -> e.getKey().name()));
        this.sorted = Collections.unmodifiableList(list);
    }

    /** Must run on the main thread (block data parsing uses the server registry). */
    static LoadedSchematic build(String name, RawSchematic raw) {
        int pn = raw.palette.length;
        BlockData[] data = new BlockData[pn];
        Material[] item = new Material[pn];
        int[] qty = new int[pn];
        for (int i = 0; i < pn; i++) {
            try {
                BlockData d = Bukkit.createBlockData(raw.palette[i]);
                Material it = BlockItems.itemFor(d);
                if (it != null) {
                    data[i] = d;
                    item[i] = it;
                    qty[i] = BlockItems.quantity(d);
                }
            } catch (IllegalArgumentException ex) {
                // Unknown block (for example from a mod): treated as unplaceable and skipped.
            }
        }
        int placeable = 0;
        for (int k = 0; k < raw.count; k++) {
            if (data[raw.pal[k]] != null) {
                placeable++;
            }
        }
        int[] x = new int[placeable];
        int[] y = new int[placeable];
        int[] z = new int[placeable];
        int[] pal = new int[placeable];
        int[] uses = new int[pn];
        int n = 0;
        for (int k = 0; k < raw.count; k++) {
            int p = raw.pal[k];
            if (data[p] == null) {
                continue;
            }
            x[n] = raw.x[k];
            y[n] = raw.y[k];
            z[n] = raw.z[k];
            pal[n] = p;
            uses[p]++;
            n++;
        }
        Map<Material, Integer> req = new EnumMap<>(Material.class);
        for (int i = 0; i < pn; i++) {
            if (item[i] != null && qty[i] > 0 && uses[i] > 0) {
                req.merge(item[i], uses[i] * qty[i], Integer::sum);
            }
        }
        return new LoadedSchematic(name, raw, raw.count - placeable, x, y, z, pal, data, item, qty, req);
    }

    public String name() {
        return name;
    }

    public int sizeX() {
        return sizeX;
    }

    public int sizeY() {
        return sizeY;
    }

    public int sizeZ() {
        return sizeZ;
    }

    /** Number of blocks the cannon will place (non-air, buildable). */
    public int size() {
        return x.length;
    }

    /** Non-air blocks that cannot be built from items (water, fire, unknown modded blocks...). */
    public int unplaceable() {
        return unplaceable;
    }

    public int x(int i) {
        return x[i];
    }

    public int y(int i) {
        return y[i];
    }

    public int z(int i) {
        return z[i];
    }

    public BlockData data(int i) {
        return palData[pal[i]];
    }

    /** The base item material that pays for block i. */
    public Material item(int i) {
        return palItem[pal[i]];
    }

    /** How many of {@link #item(int)} block i costs (0 = free). */
    public int quantity(int i) {
        return palQty[pal[i]];
    }

    /** Required items by base Material. */
    public Map<Material, Integer> requirements() {
        return requirements;
    }

    /** Requirements sorted highest count first. */
    public List<Map.Entry<Material, Integer>> sortedRequirements() {
        return sorted;
    }

    public int gunpowderNeeded(int blocksPerGunpowder) {
        return (int) Math.ceil(size() / (double) blocksPerGunpowder);
    }
}

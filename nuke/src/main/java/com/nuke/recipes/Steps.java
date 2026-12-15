package com.nuke.recipes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The 19-step crafting chain. Steps 1-18 each craft an intermediate item from vanilla materials and items made in
 * earlier steps; step 19 crafts the Nuke itself. Every intermediate is used by a later step.
 *
 * <pre>
 *  Overworld  1 Lead Lining      2 Steel Plate        3 Copper Coil
 *             4 Circuit Board    5 Fuse Wire          6 Blast Core
 *  Nether     7 Nether Alloy     8 Heat Shield        9 Thermal Core
 *            10 Glowstone Catalyst  11 Containment Frame  12 Reactor Rod
 *  End game  13 Diamond Lens    14 Focusing Array    15 Ender Capacitor
 *            16 Void Stabilizer 17 Neutron Source    18 Warhead Shell
 *  Final     19 Nuke
 * </pre>
 */
public final class Steps {

    public static final String NUKE_ID = "nuke";
    public static final List<Step> ALL;

    static {
        List<Step> l = new ArrayList<>();
        // ---- Overworld ----
        add(l, "lead_lining", "Lead Lining", "BRICK", 4, new String[] {"II", "CC"},
                'I', "IRON_INGOT", 'C', "COAL");
        add(l, "steel_plate", "Steel Plate", "COPPER_INGOT", 2, new String[] {"LI", "IL"},
                'L', "@lead_lining", 'I', "IRON_INGOT");
        add(l, "copper_coil", "Copper Coil", "PRISMARINE_CRYSTALS", 2, new String[] {"CCC", "CRC", "CCC"},
                'C', "COPPER_INGOT", 'R', "REDSTONE");
        add(l, "circuit_board", "Circuit Board", "NAUTILUS_SHELL", 1, new String[] {"RCR", "GSG", "RCR"},
                'R', "REDSTONE", 'C', "@copper_coil", 'G', "GOLD_INGOT", 'S', "@steel_plate");
        add(l, "fuse_wire", "Fuse Wire", "PRISMARINE_SHARD", 3, new String[] {"SGS", " L "},
                'S', "STRING", 'G', "GUNPOWDER", 'L', "@lead_lining");
        add(l, "blast_core", "Blast Core", "AMETHYST_SHARD", 1, new String[] {"GFG", "FTF", "GFG"},
                'G', "GUNPOWDER", 'F', "@fuse_wire", 'T', "TNT");
        // ---- Nether ----
        add(l, "nether_alloy", "Nether Alloy", "NETHER_BRICK", 2, new String[] {"QB", "BQ"},
                'Q', "QUARTZ", 'B', "@steel_plate");
        add(l, "heat_shield", "Heat Shield", "BRICK", 1, new String[] {"NNN", "MMM", "NNN"},
                'N', "@nether_alloy", 'M', "MAGMA_CREAM");
        add(l, "thermal_core", "Thermal Core", "NETHER_BRICK", 1, new String[] {" B ", "FHF", " B "},
                'B', "BLAZE_ROD", 'F', "FIRE_CHARGE", 'H', "@heat_shield");
        add(l, "glowstone_catalyst", "Glowstone Catalyst", "ECHO_SHARD", 2, new String[] {"GGG", "GCG", "GGG"},
                'G', "GLOWSTONE_DUST", 'C', "@circuit_board");
        add(l, "containment_frame", "Containment Frame", "COPPER_INGOT", 1, new String[] {"OSO", "SBS", "OSO"},
                'O', "OBSIDIAN", 'S', "@steel_plate", 'B', "@blast_core");
        add(l, "reactor_rod", "Reactor Rod", "PRISMARINE_SHARD", 2, new String[] {" C ", "TBT", " C "},
                'C', "@glowstone_catalyst", 'T', "@thermal_core", 'B', "BLAZE_POWDER");
        // ---- End game ----
        add(l, "diamond_lens", "Diamond Lens", "AMETHYST_SHARD", 1, new String[] {"DGD", "GDG", "DGD"},
                'D', "DIAMOND", 'G', "GLASS");
        add(l, "focusing_array", "Focusing Array", "DISC_FRAGMENT_5", 1, new String[] {"LRL", " F "},
                'L', "@diamond_lens", 'R', "@reactor_rod", 'F', "@containment_frame");
        add(l, "ender_capacitor", "Ender Capacitor", "HEART_OF_THE_SEA", 2, new String[] {"EPE", "PCP", "EPE"},
                'E', "ENDER_PEARL", 'P', "@copper_coil", 'C', "@circuit_board");
        add(l, "void_stabilizer", "Void Stabilizer", "NAUTILUS_SHELL", 1, new String[] {"C C", " Y "},
                'C', "@ender_capacitor", 'Y', "@focusing_array");
        add(l, "neutron_source", "Neutron Source", "ECHO_SHARD", 1, new String[] {"QQQ", "QVQ", "QNQ"},
                'Q', "QUARTZ", 'V', "@void_stabilizer", 'N', "NETHER_STAR");
        add(l, "warhead_shell", "Warhead Shell", "DISC_FRAGMENT_5", 1, new String[] {"OSO", "SUS", "OSO"},
                'O', "OBSIDIAN", 'S', "@steel_plate", 'U', "@neutron_source");
        // ---- Final ----
        add(l, NUKE_ID, "Nuke", "TNT", 1, new String[] {"TFT", "BWB", "TFT"},
                'T', "TNT", 'F', "@fuse_wire", 'B', "@blast_core", 'W', "@warhead_shell");
        ALL = List.copyOf(l);
    }

    private Steps() {
    }

    private static void add(List<Step> list, String id, String name, String base, int output,
                            String[] shape, Object... legendPairs) {
        Map<Character, String> legend = new LinkedHashMap<>();
        for (int i = 0; i < legendPairs.length; i += 2) {
            legend.put((Character) legendPairs[i], (String) legendPairs[i + 1]);
        }
        list.add(new Step(list.size() + 1, id, name, base, output, List.of(shape), Map.copyOf(legend)));
    }

    public static Step byId(String id) {
        if (id == null) {
            return null;
        }
        String wanted = id.toLowerCase(Locale.ROOT);
        for (Step s : ALL) {
            if (s.id().equals(wanted)) {
                return s;
            }
        }
        return null;
    }

    /** 1-based. */
    public static Step byNumber(int number) {
        return number >= 1 && number <= ALL.size() ? ALL.get(number - 1) : null;
    }

    public static Step nuke() {
        return ALL.get(ALL.size() - 1);
    }

    /** Names of the later steps that use this step's item. */
    public static List<String> usedIn(String id) {
        List<String> out = new ArrayList<>();
        for (Step s : ALL) {
            if (s.legend().containsValue("@" + id)) {
                out.add(s.name());
            }
        }
        return out;
    }

    /** OAK_STAIRS -> "Oak Stairs". */
    public static String pretty(String enumName) {
        if (enumName.equals("TNT")) {
            return "TNT";
        }
        StringBuilder sb = new StringBuilder(enumName.length());
        boolean upper = true;
        for (char ch : enumName.toCharArray()) {
            if (ch == '_') {
                sb.append(' ');
                upper = true;
            } else {
                sb.append(upper ? Character.toUpperCase(ch) : Character.toLowerCase(ch));
                upper = false;
            }
        }
        return sb.toString();
    }

    /** Readable name of an ingredient spec: a vanilla material or an earlier step's item. */
    public static String ingredientName(String spec) {
        if (spec.startsWith("@")) {
            Step s = byId(spec.substring(1));
            return s == null ? spec : s.name();
        }
        return pretty(spec);
    }

    /** How many of each grid character a craft uses. */
    public static Map<Character, Integer> counts(Step step) {
        Map<Character, Integer> counts = new TreeMap<>();
        for (String row : step.shape()) {
            for (char ch : row.toCharArray()) {
                if (ch != ' ') {
                    counts.merge(ch, 1, Integer::sum);
                }
            }
        }
        return counts;
    }

    /** One-line summary, for example "2 Quartz + 2 Steel Plate". */
    public static String summary(Step step) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Character, Integer> e : counts(step).entrySet()) {
            if (sb.length() > 0) {
                sb.append(" + ");
            }
            sb.append(e.getValue()).append(' ').append(ingredientName(step.legend().get(e.getKey())));
        }
        return sb.toString();
    }

    /** Plain-text lines describing one step: the grid and the legend. */
    public static List<String> describe(Step step) {
        List<String> lines = new ArrayList<>();
        lines.add("Step " + step.number() + " of " + ALL.size() + ": " + step.name() + " x" + step.output());
        for (String row : step.shape()) {
            StringBuilder sb = new StringBuilder("  ");
            for (char ch : row.toCharArray()) {
                sb.append(ch == ' ' ? '.' : ch).append(' ');
            }
            lines.add(sb.toString().stripTrailing());
        }
        for (Map.Entry<Character, Integer> e : counts(step).entrySet()) {
            lines.add("  " + e.getKey() + " = " + ingredientName(step.legend().get(e.getKey())) + " (x" + e.getValue() + ")");
        }
        return lines;
    }
}

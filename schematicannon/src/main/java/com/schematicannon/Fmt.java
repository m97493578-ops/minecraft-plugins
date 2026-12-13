package com.schematicannon;

import org.bukkit.Material;

import java.util.List;
import java.util.Locale;

/** Text formatting and paging helpers. The string/number helpers are pure so they can be unit tested. */
public final class Fmt {

    private Fmt() {
    }

    /** OAK_STAIRS -> "Oak Stairs". */
    public static String pretty(String enumName) {
        StringBuilder sb = new StringBuilder(enumName.length());
        boolean upper = true;
        for (char ch : enumName.toCharArray()) {
            if (ch == '_') {
                sb.append(' ');
                upper = true;
            } else if (upper) {
                sb.append(Character.toUpperCase(ch));
                upper = false;
            } else {
                sb.append(Character.toLowerCase(ch));
            }
        }
        return sb.toString();
    }

    public static String pretty(Material material) {
        return pretty(material.name());
    }

    /** "3 stacks + 12", "2 stacks", "12 items". Items that do not stack are shown as plain items. */
    public static String amount(int count, int stackSize) {
        if (stackSize <= 1 || count < stackSize) {
            return count + (count == 1 ? " item" : " items");
        }
        int stacks = count / stackSize;
        int rem = count % stackSize;
        String s = stacks + (stacks == 1 ? " stack" : " stacks");
        return rem == 0 ? s : s + " + " + rem;
    }

    public static int pages(int total, int perPage) {
        return Math.max(1, (total + perPage - 1) / perPage);
    }

    /** The sublist for a 1-based page, never throwing for out-of-range pages. */
    public static <T> List<T> slice(List<T> list, int page, int perPage) {
        int from = Math.max(0, (page - 1) * perPage);
        int to = Math.min(list.size(), from + perPage);
        return from >= to ? List.of() : list.subList(from, to);
    }

    public static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}

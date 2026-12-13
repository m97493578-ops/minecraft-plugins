package com.simplehomes;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Validation of home names. Pure logic, so it can be unit tested without a server. */
public final class HomeNames {

    public static final String DEFAULT = "home";
    public static final int MAX_LENGTH = 16;

    /** Words that are subcommands, so a home may not use them as a name. */
    private static final Set<String> RESERVED = Set.of("set", "delete", "del", "remove", "list", "help");
    private static final Pattern VALID = Pattern.compile("[a-z0-9_-]{1," + MAX_LENGTH + "}");

    private HomeNames() {
    }

    /** Returns the normalised (lower-case) name, or null when it is not allowed. */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.toLowerCase(Locale.ROOT);
        if (!VALID.matcher(name).matches() || RESERVED.contains(name)) {
            return null;
        }
        return name;
    }

    public static boolean isReserved(String raw) {
        return raw != null && RESERVED.contains(raw.toLowerCase(Locale.ROOT));
    }
}

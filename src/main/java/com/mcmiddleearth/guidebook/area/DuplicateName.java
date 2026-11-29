package com.mcmiddleearth.guidebook.area;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Area names Guidebook gives an Area whose file's name clashed with another's on load (see the glossary's Area
 * name). Such a name marks the Area as a duplicate by itself, so nothing else about it is stored.
 */
public final class DuplicateName {

    /** What a duplicate's name ends in, before any digits. */
    public static final String SUFFIX = "-duplicate";

    // Reluctant, so every suffix is taken off: a copy of minas-duplicate, renamed minas-duplicate-duplicate, is a copy
    // of minas too
    private static final Pattern DUPLICATE =
            Pattern.compile("(.*?)(" + Pattern.quote(SUFFIX) + "[0-9]*)+", Pattern.CASE_INSENSITIVE);

    private DuplicateName() {}

    /** Whether {@code name} ends in the suffix only Guidebook gives. */
    public static boolean isDuplicate(String name) {
        return DUPLICATE.matcher(name).matches();
    }

    /** The name the duplicate {@code name} is a copy of, with every suffix taken off, or empty if it isn't one. */
    public static Optional<String> originalName(String name) {
        Matcher matcher = DUPLICATE.matcher(name);
        return matcher.matches() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    /**
     * The first of {@code <name>-duplicate}, {@code <name>-duplicate2}, {@code <name>-duplicate3} … not taken.
     *
     * @param takenNames every name taken, in lower case
     */
    static String freeName(String name, Set<String> takenNames) {
        String candidate = name + SUFFIX;
        for (int copy = 2; takenNames.contains(candidate.toLowerCase(Locale.ROOT)); copy++) {
            candidate = name + SUFFIX + copy;
        }
        return candidate;
    }
}

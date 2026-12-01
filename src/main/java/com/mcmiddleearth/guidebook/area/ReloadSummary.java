package com.mcmiddleearth.guidebook.area;

import java.util.List;

/**
 * What a reload of every Area found, for telling staff.
 *
 * @param areaFileCount how many Area files were found, whether or not they loaded
 * @param loadedCount how many Areas are now held, of which {@code disabledCount} are Disabled
 * @param failures each problem that kept Area files from loading; one can cover many files
 * @param warnings each problem about an Area that did load
 * @param unconverted files set aside by an earlier load because their Legacy markup couldn't be converted, waiting to
 *     be fixed by hand; they aren't Area files, so aren't counted in
 *     {@code areaFileCount}
 */
public record ReloadSummary(
        int areaFileCount,
        int loadedCount,
        int disabledCount,
        List<LoadProblem> failures,
        List<LoadProblem> warnings,
        List<LoadProblem> unconverted) {

    public ReloadSummary {
        failures = List.copyOf(failures);
        warnings = List.copyOf(warnings);
        unconverted = List.copyOf(unconverted);
    }

    /** Whether every Area file found was loaded. */
    public boolean loadedAll() {
        return loadedCount == areaFileCount;
    }
}

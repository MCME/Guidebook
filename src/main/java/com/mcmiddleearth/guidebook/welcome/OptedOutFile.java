package com.mcmiddleearth.guidebook.welcome;

import java.util.Set;
import java.util.UUID;

/**
 * A way of keeping which players are Opted out from one server start to the next. Saving never throws: an
 * implementation reports its own failures, since nobody waiting on the save could do anything about one.
 */
public interface OptedOutFile {

    /** The players saved as Opted out, or nobody if nothing has been saved yet. */
    Set<UUID> load();

    /** Replaces what was saved with {@code players}. */
    void save(Set<UUID> players);
}

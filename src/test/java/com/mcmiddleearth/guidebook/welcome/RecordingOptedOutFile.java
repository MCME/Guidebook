package com.mcmiddleearth.guidebook.welcome;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Opted out players kept in memory, so tests can start with some and see each save. */
final class RecordingOptedOutFile implements OptedOutFile {

    private final Set<UUID> loaded;

    /** Every set saved, oldest first. */
    final List<Set<UUID>> saves = new ArrayList<>();

    RecordingOptedOutFile(Set<UUID> loaded) {
        this.loaded = Set.copyOf(loaded);
    }

    @Override
    public Set<UUID> load() {
        return loaded;
    }

    @Override
    public void save(Set<UUID> players) {
        saves.add(Set.copyOf(players));
    }
}

package com.mcmiddleearth.guidebook.area;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Area files kept in memory, so tests can see what was written and make a write or delete fail. Loading builds new
 * Areas from what was written, as reading the files again would.
 */
public final class InMemoryAreaFiles implements AreaFiles {

    private record Key(String world, String name) {}

    private final Map<Key, YamlConfiguration> files = new LinkedHashMap<>();
    private boolean failNextWrite;
    private boolean failNextDelete;
    private boolean failNextRename;
    private Optional<File> nextBackup = Optional.empty();
    private List<LoadProblem> nextFailures = List.of();
    private List<LoadProblem> nextWarnings = List.of();
    private final List<LoadProblem> unconverted = new ArrayList<>();

    @Override
    public Loaded loadAll() {
        List<AreaInFile> found = new ArrayList<>();
        files.forEach((key, contents) -> {
            if (AreaFileFormat.read(key.name(), contents) instanceof AreaFileFormat.Read.Found(Area area)) {
                found.add(new AreaInFile(area, key.world() + "/" + key.name() + ".yml"));
            }
        });
        // Each failure stands for one more Area file that was found but couldn't be loaded
        Loaded loaded = new Loaded(
                found, files.size() + nextFailures.size(), nextBackup, nextFailures, nextWarnings, unconverted);
        nextBackup = Optional.empty();
        nextFailures = List.of();
        nextWarnings = List.of();
        return loaded;
    }

    @Override
    public void write(Area area) throws IOException {
        if (failNextWrite) {
            failNextWrite = false;
            throw new IOException("Told to fail this write");
        }
        YamlConfiguration contents = new YamlConfiguration();
        AreaFileFormat.write(area, contents);
        files.put(new Key(area.worldName(), area.name()), contents);
    }

    @Override
    public boolean delete(String worldName, String areaName) {
        if (failNextDelete) {
            failNextDelete = false;
            return false;
        }
        return files.remove(new Key(worldName, areaName)) != null;
    }

    @Override
    public Optional<String> rename(String file, String newAreaName) {
        String world = file.substring(0, file.indexOf('/'));
        String name = file.substring(world.length() + 1, file.length() - ".yml".length());
        Key to = new Key(world, newAreaName);
        if (failNextRename || files.containsKey(to)) {
            failNextRename = false;
            return Optional.empty();
        }
        files.put(to, files.remove(new Key(world, name)));
        return Optional.of(world + "/" + newAreaName + ".yml");
    }

    /** What the file of the Area {@code areaName} in {@code worldName} holds, if there is one. */
    Optional<YamlConfiguration> contents(String worldName, String areaName) {
        return Optional.ofNullable(files.get(new Key(worldName, areaName)));
    }

    void failNextWrite() {
        failNextWrite = true;
    }

    void failNextDelete() {
        failNextDelete = true;
    }

    void failNextRename() {
        failNextRename = true;
    }

    /**
     * Makes the next load report a backup, Area files that couldn't be loaded (one per failure, besides the files
     * held), and warnings about Areas that did, as a load converting Legacy markup can.
     */
    void reportOnNextLoad(Optional<File> backup, List<LoadProblem> failures, List<LoadProblem> warnings) {
        nextBackup = backup;
        nextFailures = List.copyOf(failures);
        nextWarnings = List.copyOf(warnings);
    }

    /** Makes every load report {@code file} as set aside by an earlier load, waiting to be fixed by hand. */
    void leaveUnconverted(LoadProblem file) {
        unconverted.add(file);
    }
}

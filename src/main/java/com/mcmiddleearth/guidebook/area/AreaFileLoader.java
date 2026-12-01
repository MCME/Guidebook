package com.mcmiddleearth.guidebook.area;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Reads every Area file in the Guidebook data folder, converting any still in Legacy markup to MiniMessage (ADR 0003).
 * Before the first conversion of a load, the whole folder is copied once to a timestamped backup beside it. A converted
 * file is written back straight away. A file whose markup can't be converted is renamed to {@code .yml.unconverted}, so
 * later loads skip it until it's fixed by hand and renamed back.
 */
public final class AreaFileLoader {

    private static final String EXTENSION = ".yml";
    private static final String UNCONVERTED_EXTENSION = ".yml.unconverted";
    private static final DateTimeFormatter BACKUP_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private AreaFileLoader() {}

    /**
     * An Area file that loaded, holding MiniMessage text.
     *
     * @param shown the file as {@link LoadProblem#file} writes it
     */
    public record LoadedArea(String name, File file, String shown, YamlConfiguration config) {}

    /** What a load found, its parts as {@link AreaFiles.Loaded}'s, but with each Area's file still to be read. */
    public record Outcome(
            List<LoadedArea> areas,
            int areaFileCount,
            Optional<File> backup,
            List<LoadProblem> failures,
            List<LoadProblem> warnings,
            List<LoadProblem> unconverted) {}

    /** @param now names the backup folder */
    public static Outcome load(File dataFolder, LocalDateTime now) {
        List<LoadProblem> failures = new ArrayList<>();
        List<LoadedArea> areas = new ArrayList<>();
        // Listed before converting, so only files set aside by an earlier load are waiting
        List<LoadProblem> unconverted = filesEndingIn(dataFolder, UNCONVERTED_EXTENSION).stream()
                .map(file -> waiting(dataFolder, file))
                .toList();
        List<File> areaFiles = filesEndingIn(dataFolder, EXTENSION);
        for (File file : areaFiles) {
            YamlConfiguration config = new YamlConfiguration();
            try {
                config.load(file);
                areas.add(new LoadedArea(shortName(file), file, shown(dataFolder, file), config));
            } catch (IOException | InvalidConfigurationException ex) {
                failures.add(new LoadProblem(
                        shown(dataFolder, file),
                        "isn't valid YAML",
                        "This file isn't valid YAML: " + ex.getMessage(),
                        Optional.of("correct the YAML, then /guidebook reload.")));
            }
        }

        if (areas.stream().allMatch(area -> LegacyMarkupConverter.isMiniMessage(area.config()))) {
            return new Outcome(areas, areaFiles.size(), Optional.empty(), failures, List.of(), unconverted);
        }
        File backup = backupFolder(dataFolder, now);
        try {
            copyFolder(dataFolder.toPath(), backup.toPath());
        } catch (IOException | UncheckedIOException ex) {
            // Nothing is converted without a backup. The Legacy Areas wait for a load whose backup works
            failures.add(new LoadProblem(
                    dataFolder.getName() + "/",
                    "couldn't be backed up, so no Legacy markup was converted",
                    "Couldn't copy this folder to " + backup + " before converting Legacy markup, so no Area in"
                            + " Legacy markup was converted or loaded: " + ex.getMessage(),
                    Optional.empty()));
            List<LoadedArea> miniMessage = areas.stream()
                    .filter(area -> LegacyMarkupConverter.isMiniMessage(area.config()))
                    .toList();
            return new Outcome(miniMessage, areaFiles.size(), Optional.empty(), failures, List.of(), unconverted);
        }

        List<LoadedArea> loaded = new ArrayList<>();
        List<LoadProblem> warnings = new ArrayList<>();
        for (LoadedArea area : areas) {
            switch (LegacyMarkupConverter.convert(area.config())) {
                case LegacyMarkupConverter.AlreadyMiniMessage ignored -> loaded.add(area);
                case LegacyMarkupConverter.Converted ignored -> {
                    loaded.add(area);
                    try {
                        area.config().save(area.file());
                    } catch (IOException ex) {
                        warnings.add(new LoadProblem(
                                area.shown(),
                                "converted, but couldn't be written back",
                                "Its Legacy markup was converted to MiniMessage, but this file couldn't be written,"
                                        + " so it will be converted again on the next load: " + ex.getMessage(),
                                Optional.empty()));
                    }
                }
                case LegacyMarkupConverter.Failed failed -> failures.add(setAside(area, failed.problem()));
            }
        }
        return new Outcome(loaded, areaFiles.size(), Optional.of(backup), failures, warnings, unconverted);
    }

    private static LoadProblem setAside(LoadedArea area, String problem) {
        File unconverted = new File(area.file().getParentFile(), area.name() + UNCONVERTED_EXTENSION);
        boolean renamed = area.file().renameTo(unconverted);
        String after = renamed
                ? "It was renamed to " + unconverted.getName() + "."
                : "It couldn't be renamed to " + unconverted.getName() + ", so it will be tried again on the next"
                        + " load.";
        return new LoadProblem(
                area.shown(),
                "couldn't convert its Legacy markup" + (renamed ? ", so it was set aside" : ""),
                "Its Legacy markup couldn't be converted to MiniMessage: " + problem + ". " + after,
                renamed ? Optional.of(fixByHand(area.file().getName())) : Optional.empty());
    }

    private static LoadProblem waiting(File dataFolder, File unconverted) {
        String name = unconverted.getName();
        return new LoadProblem(
                shown(dataFolder, unconverted),
                "fix by hand",
                "Its Legacy markup couldn't be converted, so an earlier load set it aside.",
                Optional.of(fixByHand(name.substring(0, name.length() - UNCONVERTED_EXTENSION.length()) + EXTENSION)));
    }

    // What staff do about a file set aside as .yml.unconverted, which was originalName
    private static String fixByHand(String originalName) {
        return "correct its markup by hand, rename it back to " + originalName + ", then /guidebook reload.";
    }

    /** {@code file} as {@link LoadProblem#file} writes it: relative to the data folder, with {@code /} between. */
    static String shown(File dataFolder, File file) {
        return dataFolder.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/');
    }

    // Each world's Areas are in a folder named after it
    private static List<File> filesEndingIn(File dataFolder, String extension) {
        List<File> files = new ArrayList<>();
        File[] worldFolders = dataFolder.listFiles(File::isDirectory);
        if (worldFolders == null) {
            return files;
        }
        for (File worldFolder : worldFolders) {
            File[] matching = worldFolder.listFiles(
                    file -> file.isFile() && file.getName().endsWith(extension));
            if (matching != null) {
                files.addAll(List.of(matching));
            }
        }
        return files;
    }

    private static String shortName(File file) {
        String name = file.getName();
        return name.substring(0, name.length() - EXTENSION.length());
    }

    // Seconds apart is enough in practice, but a quick reload mustn't fail on an existing backup
    private static File backupFolder(File dataFolder, LocalDateTime now) {
        String name = dataFolder.getName() + "-legacy-backup-" + now.format(BACKUP_TIME);
        File backup = new File(dataFolder.getParentFile(), name);
        for (int copy = 2; backup.exists(); copy++) {
            backup = new File(dataFolder.getParentFile(), name + "-" + copy);
        }
        return backup;
    }

    private static void copyFolder(Path from, Path to) throws IOException {
        try (Stream<Path> paths = Files.walk(from)) {
            paths.forEach(path -> {
                try {
                    Files.copy(path, to.resolve(from.relativize(path)));
                } catch (IOException ex) {
                    throw new UncheckedIOException(ex);
                }
            });
        }
    }
}

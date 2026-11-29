package com.mcmiddleearth.guidebook.area;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Area files kept as YAML in Guidebook's data folder, one subfolder per world holding {@code <Area name>.yml}. Loading
 * converts Legacy markup as {@link AreaFileLoader} describes. The keys each file holds are {@link AreaFileFormat}'s.
 */
public final class AreaFolder implements AreaFiles {

    private final File dataFolder;

    /** Creates {@code dataFolder} if it doesn't exist yet. */
    public AreaFolder(File dataFolder) {
        this.dataFolder = dataFolder;
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }
    }

    @Override
    public Loaded loadAll() {
        AreaFileLoader.Outcome outcome = AreaFileLoader.load(dataFolder, LocalDateTime.now());
        List<AreaInFile> found = new ArrayList<>();
        List<LoadProblem> failures = new ArrayList<>(outcome.failures());
        for (AreaFileLoader.LoadedArea loaded : outcome.areas()) {
            String areaName = loaded.name();
            switch (AreaFileFormat.read(areaName, loaded.config())) {
                case AreaFileFormat.Read.Found(Area area) -> found.add(new AreaInFile(area, loaded.shown()));
                case AreaFileFormat.Read.Unreadable(String why) ->
                    failures.add(new LoadProblem(
                            loaded.shown(),
                            why,
                            "This file " + why + ".",
                            Optional.of("correct the file, then /guidebook reload.")));
            }
        }
        return new Loaded(
                found, outcome.areaFileCount(), outcome.backup(), failures, outcome.warnings(), outcome.unconverted());
    }

    @Override
    public void write(Area area) throws IOException {
        final String areaName = area.name();
        FileConfiguration config = new YamlConfiguration();
        AreaFileFormat.write(area, config);

        File dataFile = fileOf(area.worldName(), areaName);
        dataFile.getParentFile().mkdir();
        config.save(dataFile);
    }

    @Override
    public boolean delete(String worldName, String areaName) {
        return fileOf(worldName, areaName).delete();
    }

    @Override
    public Optional<String> rename(String file, String newAreaName) {
        File from = new File(dataFolder, file);
        File to = new File(from.getParentFile(), newAreaName + ".yml");
        try {
            // Unlike File.renameTo, refuses to replace a file already there
            Files.move(from.toPath(), to.toPath());
        } catch (IOException ex) {
            return Optional.empty();
        }
        return Optional.of(AreaFileLoader.shown(dataFolder, to));
    }

    private File fileOf(String worldName, String areaName) {
        return new File(new File(dataFolder, worldName), areaName + ".yml");
    }
}

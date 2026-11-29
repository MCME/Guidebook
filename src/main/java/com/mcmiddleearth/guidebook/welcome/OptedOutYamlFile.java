package com.mcmiddleearth.guidebook.welcome;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/** The Opted out players kept as a list of UUIDs in a YAML file at the top of Guidebook's data folder. */
public final class OptedOutYamlFile implements OptedOutFile {

    private static final String FILE_NAME = "opted-out.yml";
    private static final String PLAYERS_KEY = "players";

    private final File file;
    private final Logger logger;

    public OptedOutYamlFile(File dataFolder, Logger logger) {
        this.file = new File(dataFolder, FILE_NAME);
        this.logger = logger;
    }

    @Override
    public Set<UUID> load() {
        return players(YamlConfiguration.loadConfiguration(file).getStringList(PLAYERS_KEY), file, logger);
    }

    /** The players {@code ids} name. An id that isn't a UUID is logged as found in {@code source}, and skipped. */
    static Set<UUID> players(List<String> ids, File source, Logger logger) {
        Set<UUID> players = new HashSet<>();
        for (String id : ids) {
            try {
                players.add(UUID.fromString(id));
            } catch (IllegalArgumentException ex) {
                // One bad line, say from a hand edit, mustn't stop Guidebook enabling
                logger.warning("Skipped \"" + id + "\" in " + source + ", which isn't a player's UUID.");
            }
        }
        return players;
    }

    @Override
    public void save(Set<UUID> players) {
        try {
            write(players);
        } catch (IOException ex) {
            logger.log(Level.SEVERE, "Couldn't save the Opted out players to " + file, ex);
        }
    }

    /** Where the Opted out players are kept. */
    File file() {
        return file;
    }

    /** Like {@link #save}, but a failure is thrown, for a caller that must act on it. */
    void write(Set<UUID> players) throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set(PLAYERS_KEY, players.stream().map(UUID::toString).sorted().toList());
        yaml.save(file);
    }
}

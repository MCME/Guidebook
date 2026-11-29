package com.mcmiddleearth.guidebook.welcome;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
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
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        Set<UUID> players = new HashSet<>();
        for (String id : yaml.getStringList(PLAYERS_KEY)) {
            try {
                players.add(UUID.fromString(id));
            } catch (IllegalArgumentException ex) {
                // One bad line, say from a hand edit, mustn't stop Guidebook enabling
                logger.warning("Skipped \"" + id + "\" in " + file + ", which isn't a player's UUID.");
            }
        }
        return players;
    }

    @Override
    public void save(Set<UUID> players) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set(PLAYERS_KEY, players.stream().map(UUID::toString).sorted().toList());
        try {
            yaml.save(file);
        } catch (IOException ex) {
            logger.log(Level.SEVERE, "Couldn't save the Opted out players to " + file, ex);
        }
    }
}

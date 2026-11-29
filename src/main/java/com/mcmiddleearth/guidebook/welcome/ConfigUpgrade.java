package com.mcmiddleearth.guidebook.welcome;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Upgrades a config.yml written by Guidebook 2.0.1 or earlier, which kept the Opted out players in it.
 *
 * <p>Delete it, its test and its call in the plugin once every server has started 2.1.0 or later. {@link
 * OptedOutYamlFile}'s {@code write}, {@code file} and {@code players} are package-private only for it, and can then
 * fold back into {@code save} and {@code load}.
 */
public final class ConfigUpgrade {

    private static final String OPTED_OUT_KEY = "excludedPlayers";

    private ConfigUpgrade() {}

    /**
     * Moves the Opted out players from {@code dataFolder}'s config.yml into {@code optedOutFile}, joining any already
     * there, then writes config.yml once without them and with the server's Display named and explained as in {@code
     * shipped}. Does nothing to a config.yml that no longer holds them, so it can run on every start. It is the one
     * exception to ADR 0010, safe only when it runs before config.yml is first read.
     *
     * <p>A failure is logged, and leaves the players in config.yml for the next start to move.
     *
     * @param shipped config.yml as it is in Guidebook's jar
     */
    public static void run(File dataFolder, OptedOutYamlFile optedOutFile, YamlConfiguration shipped, Logger logger) {
        File configFile = new File(dataFolder, "config.yml");
        YamlConfiguration config = YamlConfiguration.loadConfiguration(configFile);
        if (!config.contains(OPTED_OUT_KEY)) {
            return;
        }
        Set<UUID> optedOut = new HashSet<>(optedOutFile.load());
        optedOut.addAll(OptedOutYamlFile.players(config.getStringList(OPTED_OUT_KEY), configFile, logger));
        try {
            optedOutFile.write(optedOut);
        } catch (IOException ex) {
            logger.log(
                    Level.SEVERE,
                    "Couldn't move the Opted out players from " + configFile + " to " + optedOutFile.file()
                            + ". Guidebook will try again when it next starts.",
                    ex);
            return;
        }

        config.set(OPTED_OUT_KEY, null);
        if (!config.contains(DisplaySwitchboard.CONFIG_KEY)) {
            config.set(DisplaySwitchboard.CONFIG_KEY, shipped.get(DisplaySwitchboard.CONFIG_KEY));
        }
        // Bukkit gives a blank line above a key as a null comment, which explains nothing
        List<String> comments = new ArrayList<>(config.getComments(DisplaySwitchboard.CONFIG_KEY));
        if (comments.stream().allMatch(line -> line == null || line.isBlank())) {
            comments.addAll(shipped.getComments(DisplaySwitchboard.CONFIG_KEY));
            config.setComments(DisplaySwitchboard.CONFIG_KEY, comments);
        }
        try {
            config.save(configFile);
        } catch (IOException ex) {
            // The players are safe in their own file. The next start merges them again, which changes nothing
            logger.log(
                    Level.SEVERE,
                    "Moved the Opted out players to " + optedOutFile.file() + ", but couldn't remove them from "
                            + configFile + ". Guidebook will try again when it next starts.",
                    ex);
            return;
        }
        logger.info("Moved the Opted out players from " + configFile + " to " + optedOutFile.file() + ".");
    }
}

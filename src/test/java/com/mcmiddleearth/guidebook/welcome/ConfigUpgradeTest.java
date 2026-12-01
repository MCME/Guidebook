package com.mcmiddleearth.guidebook.welcome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigUpgradeTest {

    static final UUID FRODO = UUID.fromString("00000000-0000-0000-0000-000000000001");
    static final UUID SAM = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @TempDir
    Path dataFolder;

    final List<LogRecord> logged = new ArrayList<>();
    final Logger logger = recordingLogger();

    OptedOutYamlFile optedOutFile() {
        return new OptedOutYamlFile(dataFolder.toFile(), logger);
    }

    /** config.yml as Guidebook ships it, from the plugin's jar. */
    static YamlConfiguration shipped() {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
                Objects.requireNonNull(ConfigUpgradeTest.class.getResourceAsStream("/config.yml")),
                StandardCharsets.UTF_8));
    }

    void config(String contents) throws IOException {
        Files.writeString(dataFolder.resolve("config.yml"), contents);
    }

    void upgrade() {
        ConfigUpgrade.run(dataFolder.toFile(), optedOutFile(), shipped(), logger);
    }

    @Test
    void aTwoPointOConfigsOptedOutPlayersMoveToTheirOwnFile() throws IOException {
        config("excludedPlayers:\n- " + FRODO + "\n- " + SAM + "\n");

        upgrade();

        assertEquals(Set.of(FRODO, SAM), optedOutFile().load());
    }

    @Test
    void theMovedPlayersJoinThoseAlreadyInTheirOwnFile() throws IOException {
        // As after a spell back on 2.0.1, whose players opted out into config.yml again
        optedOutFile().write(Set.of(FRODO));
        config("excludedPlayers:\n- " + SAM + "\n");

        upgrade();

        assertEquals(Set.of(FRODO, SAM), optedOutFile().load());
    }

    @Test
    void configLosesTheOptedOutPlayersAndKeepsEverythingElse() throws IOException {
        config("# Our Display\ndisplay: typewriter\n# Not Guidebook's\nother: 5\nexcludedPlayers:\n- " + FRODO + "\n");

        upgrade();

        YamlConfiguration config = upgradedConfig();
        assertFalse(config.contains("excludedPlayers"));
        assertEquals("typewriter", config.getString("display"));
        assertEquals(5, config.getInt("other"));
        assertEquals(List.of("Our Display"), config.getComments("display"));
        assertEquals(List.of("Not Guidebook's"), config.getComments("other"));
    }

    @Test
    void aTwoPointOConfigGainsTheDisplayWithItsShippedComment() throws IOException {
        config("excludedPlayers:\n- " + FRODO + "\n");

        upgrade();

        YamlConfiguration config = upgradedConfig();
        assertEquals("chat", config.getString("display"));
        assertEquals(shipped().getComments("display"), config.getComments("display"));
        assertFalse(config.getComments("display").isEmpty());
    }

    @Test
    void aDisplayChosenBeforeTheUpgradeKeepsItsValueAndGainsTheComment() throws IOException {
        config("display: typewriter\nexcludedPlayers: []\n");

        upgrade();

        YamlConfiguration config = upgradedConfig();
        assertEquals("typewriter", config.getString("display"));
        assertEquals(shipped().getComments("display"), config.getComments("display"));
    }

    @Test
    void aDisplayWithOnlyABlankLineAboveItGainsTheComment() throws IOException {
        config("other: 1\n\ndisplay: typewriter\nexcludedPlayers: []\n");

        upgrade();

        // The blank line stays, with the comment under it
        List<String> expected = new ArrayList<>();
        expected.add(null);
        expected.addAll(shipped().getComments("display"));
        assertEquals(expected, upgradedConfig().getComments("display"));
    }

    @Test
    void aConfigWithNoOptedOutPlayersIsLeftExactlyAsItIs() throws IOException {
        String staffs = "display:   typewriter   # set by hand\n";
        config(staffs);

        upgrade();

        assertEquals(staffs, Files.readString(dataFolder.resolve("config.yml")));
        assertFalse(Files.exists(dataFolder.resolve("opted-out.yml")));
    }

    @Test
    void aSecondStartChangesNeitherFile() throws IOException {
        config("excludedPlayers:\n- " + FRODO + "\n");
        upgrade();
        String config = Files.readString(dataFolder.resolve("config.yml"));
        String optedOut = Files.readString(dataFolder.resolve("opted-out.yml"));

        upgrade();

        assertEquals(config, Files.readString(dataFolder.resolve("config.yml")));
        assertEquals(optedOut, Files.readString(dataFolder.resolve("opted-out.yml")));
    }

    @Test
    void anOptedOutFileThatCantBeWrittenLeavesConfigForTheNextStartToTryAgain() throws IOException {
        String old = "excludedPlayers:\n- " + FRODO + "\n";
        config(old);
        // A folder where the file should be can't be written over
        Files.createDirectory(dataFolder.resolve("opted-out.yml"));

        upgrade();

        assertEquals(old, Files.readString(dataFolder.resolve("config.yml")));
        assertEquals(1, logged.size());
        assertEquals(Level.SEVERE, logged.getFirst().getLevel());
        assertNotNull(logged.getFirst().getThrown());
    }

    @Test
    void aConfigThatCantBeRewrittenIsLoggedAndItsPlayersAreStillMoved() throws IOException {
        config("excludedPlayers:\n- " + FRODO + "\n");
        assertTrue(dataFolder.resolve("config.yml").toFile().setWritable(false));

        upgrade();

        assertEquals(Set.of(FRODO), optedOutFile().load());
        assertEquals(1, logged.size());
        assertEquals(Level.SEVERE, logged.getFirst().getLevel());
        assertNotNull(logged.getFirst().getThrown());
    }

    @Test
    void theUpgradeIsLoggedOnceNamingBothFiles() throws IOException {
        config("excludedPlayers:\n- " + FRODO + "\n");

        upgrade();

        assertEquals(1, logged.size());
        String message = logged.getFirst().getMessage();
        assertTrue(message.contains("config.yml") && message.contains("opted-out.yml"), message);
    }

    YamlConfiguration upgradedConfig() {
        return YamlConfiguration.loadConfiguration(
                dataFolder.resolve("config.yml").toFile());
    }

    private Logger recordingLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                logged.add(record);
            }

            @Override
            public void flush() {}

            @Override
            public void close() {}
        });
        return logger;
    }
}

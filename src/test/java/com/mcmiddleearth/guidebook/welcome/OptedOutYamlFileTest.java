package com.mcmiddleearth.guidebook.welcome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OptedOutYamlFileTest {

    @TempDir
    Path dataFolder;

    final List<LogRecord> logged = new ArrayList<>();

    OptedOutYamlFile file() {
        return new OptedOutYamlFile(dataFolder.toFile(), recordingLogger());
    }

    @Test
    void theOptedOutPlayersSavedAreLoadedAfterARestart() {
        Set<UUID> players = Set.of(UUID.randomUUID(), UUID.randomUUID());

        file().save(players);

        assertEquals(players, file().load());
    }

    @Test
    void withNoFileNobodyIsOptedOut() {
        assertEquals(Set.of(), file().load());
        assertEquals(List.of(), logged);
    }

    @Test
    void aMalformedEntryIsLoggedAndTheOtherPlayersStillLoad() throws IOException {
        UUID player = UUID.randomUUID();
        Files.writeString(dataFolder.resolve("opted-out.yml"), "players:\n- not-a-uuid\n- " + player + "\n");

        assertEquals(Set.of(player), file().load());
        assertEquals(1, logged.size());
        assertTrue(
                logged.getFirst().getMessage().contains("not-a-uuid"),
                logged.getFirst().getMessage());
    }

    @Test
    void aSaveThatCantBeWrittenIsLoggedWithItsCauseAndDoesntThrow() throws IOException {
        // A folder where the file should be can't be written over
        Files.createDirectory(dataFolder.resolve("opted-out.yml"));

        file().save(Set.of(UUID.randomUUID()));

        assertEquals(1, logged.size());
        assertEquals(Level.SEVERE, logged.getFirst().getLevel());
        assertNotNull(logged.getFirst().getThrown());
    }

    @Test
    void aWriteThatCantBeDoneThrowsForItsCallerAndLogsNothing() throws IOException {
        Files.createDirectory(dataFolder.resolve("opted-out.yml"));

        assertThrows(IOException.class, () -> file().write(Set.of(UUID.randomUUID())));
        assertEquals(List.of(), logged);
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

package com.mcmiddleearth.guidebook.area;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Renaming Area files on disk, as a reload does to a file whose name clashes with another's. */
class AreaFolderRenameTest {

    @TempDir
    Path dataFolder;

    private AreaFolder folder() {
        return new AreaFolder(dataFolder.toFile());
    }

    private void fileOf(String worldName, String name) throws IOException {
        folder().write(TestAreas.area(name, worldName, new AreaGeometry.Sphere(0, 64, 0, 5)));
    }

    @Test
    void reloadRenamesTheClashingFileInItsOwnFolderAndLoadsBoth() throws IOException {
        fileOf("world", "Minas");
        fileOf("world_nether", "minas");
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        AreaStore store = new AreaStore(folder(), new RecordingMarkerLayer(), logger);

        store.reload();

        assertEquals("world", store.find("Minas").orElseThrow().worldName());
        assertEquals(
                "minas-duplicate", store.find("minas-duplicate").orElseThrow().name());
        assertTrue(Files.isRegularFile(dataFolder.resolve("world_nether/minas-duplicate.yml")));
        assertFalse(Files.exists(dataFolder.resolve("world_nether/minas.yml")));
    }

    @Test
    void aRenameReturnsTheNewFileAsLoadProblemsWriteIt() throws IOException {
        fileOf("world", "minas");

        assertEquals(Optional.of("world/minas-duplicate.yml"), folder().rename("world/minas.yml", "minas-duplicate"));
    }

    @Test
    void aRenameOntoAnExistingFileFailsAndLeavesBoth() throws IOException {
        fileOf("world", "minas");
        fileOf("world", "edoras");

        assertEquals(Optional.empty(), folder().rename("world/minas.yml", "edoras"));
        assertTrue(Files.isRegularFile(dataFolder.resolve("world/minas.yml")));
        assertTrue(Files.isRegularFile(dataFolder.resolve("world/edoras.yml")));
    }
}

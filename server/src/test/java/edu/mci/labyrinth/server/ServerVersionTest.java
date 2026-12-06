package edu.mci.labyrinth.server;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ServerVersionTest {

    @Test
    void readsProjectVersionWrittenByBuild() {
        String version = ServerVersion.current();

        assertFalse(version.contains("${"), "build must replace the placeholder");
        assertTrue(version.matches("\\d+\\.\\d+\\.\\d+.*"), "semantic version expected");
    }
}

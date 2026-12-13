package edu.mci.labyrinth.server.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class DirectorySettingsTest {

    @Test
    @Tag("F-101")
    void hidesTheTeamKeyInText() {
        DirectorySettings settings = new DirectorySettings("secret-key", "10.0.0.5");

        assertFalse(settings.toString().contains("secret-key"));
        assertTrue(settings.toString().contains("10.0.0.5"));
    }

    @Test
    @Tag("F-105")
    void blankKeyMeansNoDirectory() {
        assertFalse(new DirectorySettings(" ", "localhost").hasApiKey());
        assertTrue(new DirectorySettings("key", "localhost").hasApiKey());
        assertTrue(new DirectorySettings("", "localhost").toString().contains("(none)"));
    }

    @Test
    void rejectsMissingValues() {
        assertThrows(NullPointerException.class, () -> new DirectorySettings(null, "localhost"));
        assertThrows(NullPointerException.class, () -> new DirectorySettings("key", null));
    }

    @Test
    @Tag("A-45")
    void defaultHostIsNotLoopback() {
        String host = DirectorySettings.defaultHost();

        assertNotNull(host);
        assertFalse(host.startsWith("127."));
    }
}

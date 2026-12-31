package edu.mci.labyrinth.server.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.server.config.DirectorySettings;
import edu.mci.labyrinth.server.config.ServerSettings;
import edu.mci.labyrinth.server.config.SettingKey;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Tests the settings form without a window (F-201, F-202).
 */
class SettingsViewModelTest {

    private final SettingsViewModel viewModel = new SettingsViewModel(ServerSettings.DEFAULTS);

    @Test
    @Tag("F-201")
    void showsInitialSettings() {
        assertEquals("9000", viewModel.text(SettingKey.PORT).get());
        assertEquals("Labyrinth Gruppe 6", viewModel.text(SettingKey.SERVER_NAME).get());
        assertTrue(viewModel.autostartProperty().get());
    }

    @Test
    @Tag("F-201")
    void submitsChangedSettings() {
        viewModel.text(SettingKey.PORT).set("9100");
        viewModel.autostartProperty().set(false);

        ServerSettings settings = viewModel.submit().orElseThrow();

        assertEquals(9100, settings.port());
        assertFalse(settings.autostart());
        assertEquals(List.of(), viewModel.errors());
    }

    @Test
    @Tag("F-202")
    void listsReasonsOfRejectedValues() {
        viewModel.text(SettingKey.PORT).set("80");
        viewModel.text(SettingKey.ROWS).set("8");

        Optional<ServerSettings> settings = viewModel.submit();

        assertTrue(settings.isEmpty());
        assertEquals(2, viewModel.errors().size());
        assertTrue(viewModel.errors().get(0).startsWith("Port:"));
        assertTrue(viewModel.errors().get(1).startsWith("Zeilen:"));
    }

    @Test
    @Tag("F-202")
    void clearsErrorsAfterValidSubmit() {
        viewModel.text(SettingKey.PORT).set("80");
        viewModel.submit();

        viewModel.text(SettingKey.PORT).set("9000");
        viewModel.submit();

        assertEquals(List.of(), viewModel.errors());
    }

    @Test
    void loadResetsFieldsAndErrors() {
        viewModel.text(SettingKey.PORT).set("80");
        viewModel.submit();

        viewModel.load(ServerSettings.DEFAULTS);

        assertEquals("9000", viewModel.text(SettingKey.PORT).get());
        assertEquals(List.of(), viewModel.errors());
    }

    @Test
    @Tag("A-45")
    void showsDefaultHostIfNoneIsSet() {
        assertEquals(DirectorySettings.defaultHost(), viewModel.text(SettingKey.HOST).get());
    }

    @Test
    @Tag("A-45")
    void submitsUnchangedDefaultHostAsEmpty() {
        ServerSettings settings = viewModel.submit().orElseThrow();

        assertEquals("", settings.host());
    }

    @Test
    @Tag("A-45")
    void submitsEmptyHostAsEmpty() {
        viewModel.text(SettingKey.HOST).set("");

        ServerSettings settings = viewModel.submit().orElseThrow();

        assertEquals("", settings.host());
    }

    @Test
    @Tag("A-45")
    void submitsAndShowsOwnHost() {
        viewModel.text(SettingKey.HOST).set("labyrinth.example.org");

        ServerSettings settings = viewModel.submit().orElseThrow();
        SettingsViewModel nextStart = new SettingsViewModel(settings);

        assertEquals("labyrinth.example.org", settings.host());
        assertEquals("labyrinth.example.org", nextStart.text(SettingKey.HOST).get());
    }

    @Test
    void autostartHasNoTextField() {
        assertThrows(IllegalArgumentException.class, () -> viewModel.text(SettingKey.AUTOSTART));
    }
}

package edu.mci.labyrinth.client.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.navigation.Screen;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("M-03")
class ScreenLoaderTest {

    @Test
    void hasALayoutForEveryScreen() {
        for (Screen screen : Screen.values()) {
            assertNotNull(ScreenLoader.resource(ScreenLoader.fxmlFile(screen)), screen.name());
        }
    }

    @Test
    void namesLayoutsAfterTheirScreen() {
        assertEquals("connection.fxml", ScreenLoader.fxmlFile(Screen.CONNECTION));
        assertEquals("game.fxml", ScreenLoader.fxmlFile(Screen.GAME));
    }

    @Test
    void providesTheSharedStylesheet() {
        assertTrue(ScreenLoader.stylesheet().endsWith("client.css"));
    }

    @Test
    void reportsAMissingResource() {
        assertThrows(IllegalStateException.class, () -> ScreenLoader.resource("missing.fxml"));
    }
}

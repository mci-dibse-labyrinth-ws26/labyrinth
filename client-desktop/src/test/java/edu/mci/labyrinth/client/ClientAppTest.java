package edu.mci.labyrinth.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.mci.labyrinth.client.navigation.Screen;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ClientAppTest {

    @Test
    @Tag("M-03")
    void namesTheScreenInTheWindowTitle() {
        assertEquals("Das verrückte Labyrinth – Lobby", ClientApp.windowTitle(Screen.LOBBY));
    }

    @Test
    void opensAtTheMinimumResolution() {
        assertEquals(1280, ClientApp.WIDTH);
        assertEquals(720, ClientApp.HEIGHT);
    }
}

package edu.mci.labyrinth.client.viewmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ConnectionViewModelTest {

    private static final ServerEntry SERVER =
            new ServerEntry("Gruppe 6", "localhost", 9000, "Lobby", 1, 4);

    private final Navigator navigator = new Navigator(Screen.CONNECTION);
    private final ClientSession session = new ClientSession();
    private final List<ServerEntry> directory = new ArrayList<>(List.of(SERVER));
    private final ConnectionViewModel viewModel =
            new ConnectionViewModel(navigator, session, () -> List.copyOf(directory));

    @Test
    @Tag("F-301")
    void loadsTheServerListOnCreation() {
        assertEquals(List.of(SERVER), viewModel.servers());
        assertEquals("1 Server gefunden.", viewModel.statusMessageProperty().get());
    }

    @Test
    @Tag("F-301")
    void refreshLoadsTheListAgainAndClearsTheSelection() {
        viewModel.selectedServerProperty().set(SERVER);
        ServerEntry other = new ServerEntry("Gruppe 2", "10.0.0.12", 9000, "Lobby", 0, 4);
        directory.add(other);

        viewModel.refresh();

        assertEquals(List.of(SERVER, other), viewModel.servers());
        assertNull(viewModel.selectedServerProperty().get());
    }

    @Test
    @Tag("F-301")
    void reportsAnEmptyList() {
        directory.clear();

        viewModel.refresh();

        assertTrue(viewModel.servers().isEmpty());
        assertTrue(viewModel.statusMessageProperty().get().startsWith("Keine Server"));
    }

    @Test
    @Tag("F-301")
    void connectsOnlyWithASelectedServer() {
        assertFalse(viewModel.canConnectToSelectedProperty().get());
        viewModel.connectToSelected();
        assertEquals(Screen.CONNECTION, navigator.currentScreen());

        viewModel.selectedServerProperty().set(SERVER);
        assertTrue(viewModel.canConnectToSelectedProperty().get());
        viewModel.connectToSelected();

        assertEquals(Screen.LOGIN, navigator.currentScreen());
        assertEquals(SERVER, session.serverProperty().get());
    }

    @Test
    @Tag("F-302")
    void connectsDirectlyByHostAndPort() {
        viewModel.hostProperty().set(" 192.168.0.5 ");
        viewModel.portProperty().set("9100");

        assertTrue(viewModel.canConnectDirectlyProperty().get());
        viewModel.connectDirectly();

        assertEquals(Screen.LOGIN, navigator.currentScreen());
        assertEquals(ServerEntry.direct("192.168.0.5", 9100), session.serverProperty().get());
    }

    @Test
    @Tag("F-302")
    void suggestsTheDefaultAddress() {
        assertEquals(ConnectionViewModel.DEFAULT_HOST, viewModel.hostProperty().get());
        assertEquals("9000", viewModel.portProperty().get());
        assertTrue(viewModel.canConnectDirectlyProperty().get());
    }

    @Test
    @Tag("F-302")
    void rejectsAnInvalidDirectAddress() {
        viewModel.hostProperty().set("my host");
        assertFalse(viewModel.canConnectDirectlyProperty().get());

        viewModel.hostProperty().set("");
        assertFalse(viewModel.canConnectDirectlyProperty().get());

        viewModel.hostProperty().set("localhost");
        viewModel.portProperty().set("70000");
        assertFalse(viewModel.canConnectDirectlyProperty().get());

        viewModel.connectDirectly();
        assertEquals(Screen.CONNECTION, navigator.currentScreen());
        assertNull(session.serverProperty().get());
    }

    @Test
    @Tag("F-302")
    void parsesOnlyValidPorts() {
        assertEquals(Optional.of(1), ConnectionViewModel.parsePort("1"));
        assertEquals(Optional.of(65_535), ConnectionViewModel.parsePort(" 65535 "));
        assertEquals(Optional.empty(), ConnectionViewModel.parsePort("0"));
        assertEquals(Optional.empty(), ConnectionViewModel.parsePort("65536"));
        assertEquals(Optional.empty(), ConnectionViewModel.parsePort("abc"));
        assertEquals(Optional.empty(), ConnectionViewModel.parsePort(null));
    }
}

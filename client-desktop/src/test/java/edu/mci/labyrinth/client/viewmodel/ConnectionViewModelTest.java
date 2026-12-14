package edu.mci.labyrinth.client.viewmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.directory.DirectoryServerList;
import edu.mci.labyrinth.client.directory.ServerListResult;
import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ConnectionViewModelTest {

    private static final ServerEntry SERVER =
            new ServerEntry("Gruppe 6", "localhost", 9000, "Lobby", 1, 4);

    private final Navigator navigator = new Navigator(Screen.CONNECTION);
    private final ClientSession session = new ClientSession();
    private final List<ServerEntry> directory = new ArrayList<>(List.of(SERVER));
    private final List<String> requestedUrls = new ArrayList<>();
    private boolean directoryReachable = true;
    private final ConnectionViewModel viewModel = new ConnectionViewModel(
            navigator, session, this::askDirectory, Runnable::run, Runnable::run);

    private ServerListResult askDirectory(String url) {
        requestedUrls.add(url);
        return directoryReachable ? ServerListResult.of(directory) : ServerListResult.unreachable();
    }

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
    @Tag("F-308")
    void tellsAnUnreachableDirectoryFromAnEmptyOne() {
        directoryReachable = false;

        viewModel.refresh();

        assertTrue(viewModel.servers().isEmpty());
        assertEquals("Verzeichnis http://localhost:8080 nicht erreichbar. Direkt verbinden ist "
                + "weiterhin möglich.", viewModel.statusMessageProperty().get());
    }

    @Test
    @Tag("F-301")
    void treatsAFailingDirectoryAsUnreachable() {
        ConnectionViewModel failing = new ConnectionViewModel(navigator, session, url -> {
            throw new IllegalStateException("broken");
        }, Runnable::run, Runnable::run);

        assertTrue(failing.statusMessageProperty().get().contains("nicht erreichbar"));
        assertFalse(failing.loadingProperty().get());
    }

    @Test
    @Tag("F-105")
    void asksTheDirectoryEnteredOnTheScreen() {
        assertEquals(List.of(DirectoryServerList.DEFAULT_URL), requestedUrls);

        viewModel.directoryUrlProperty().set(" http://10.0.0.1:8080 ");
        viewModel.refresh();

        assertEquals("http://10.0.0.1:8080", requestedUrls.get(1));
        assertEquals("http://10.0.0.1:8080", session.directoryUrlProperty().get());
    }

    @Test
    @Tag("F-105")
    void startsWithTheDirectoryOfTheSession() {
        session.directoryUrlProperty().set("https://directory.example:8443");
        requestedUrls.clear();

        ConnectionViewModel other = new ConnectionViewModel(
                navigator, session, this::askDirectory, Runnable::run, Runnable::run);

        assertEquals("https://directory.example:8443", other.directoryUrlProperty().get());
        assertEquals(List.of("https://directory.example:8443"), requestedUrls);
    }

    @Test
    @Tag("F-105")
    void rejectsAnInvalidDirectoryAddressWithoutRequest() {
        viewModel.directoryUrlProperty().set("localhost:8080");

        viewModel.refresh();

        assertEquals(1, requestedUrls.size());
        assertTrue(viewModel.servers().isEmpty());
        assertTrue(viewModel.statusMessageProperty().get().startsWith("Bitte eine gültige"));
        assertEquals(DirectoryServerList.DEFAULT_URL, session.directoryUrlProperty().get());
    }

    @Test
    @Tag("F-105")
    void acceptsOnlyHttpAddressesForTheDirectory() {
        assertTrue(ConnectionViewModel.isValidDirectoryUrl("http://localhost:8080"));
        assertTrue(ConnectionViewModel.isValidDirectoryUrl("HTTPS://10.0.0.1"));
        assertFalse(ConnectionViewModel.isValidDirectoryUrl("ftp://localhost"));
        assertFalse(ConnectionViewModel.isValidDirectoryUrl("localhost:8080"));
        assertFalse(ConnectionViewModel.isValidDirectoryUrl("http://"));
        assertFalse(ConnectionViewModel.isValidDirectoryUrl("not a url"));
        assertFalse(ConnectionViewModel.isValidDirectoryUrl(" "));
        assertFalse(ConnectionViewModel.isValidDirectoryUrl(null));
    }

    @Test
    @Tag("F-301")
    void loadsTheListInTheBackground() {
        Queue<Runnable> backgroundTasks = new ArrayDeque<>();
        Queue<Runnable> uiTasks = new ArrayDeque<>();
        ConnectionViewModel slow = new ConnectionViewModel(
                navigator, session, this::askDirectory, backgroundTasks::add, uiTasks::add);

        assertTrue(slow.loadingProperty().get());
        assertEquals(ConnectionViewModel.LOADING_MESSAGE, slow.statusMessageProperty().get());
        assertTrue(slow.servers().isEmpty());

        backgroundTasks.remove().run();
        assertTrue(slow.servers().isEmpty());
        uiTasks.remove().run();

        assertFalse(slow.loadingProperty().get());
        assertEquals(List.of(SERVER), slow.servers());
    }

    @Test
    @Tag("F-301")
    void dropsTheAnswerOfAnOlderRefresh() {
        Queue<Runnable> backgroundTasks = new ArrayDeque<>();
        ConnectionViewModel slow = new ConnectionViewModel(
                navigator, session, this::askDirectory, backgroundTasks::add, Runnable::run);
        slow.refresh();
        Runnable first = backgroundTasks.remove();
        Runnable second = backgroundTasks.remove();

        directory.clear();
        second.run();
        directory.add(SERVER);
        first.run();

        assertTrue(slow.servers().isEmpty());
        assertFalse(slow.loadingProperty().get());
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

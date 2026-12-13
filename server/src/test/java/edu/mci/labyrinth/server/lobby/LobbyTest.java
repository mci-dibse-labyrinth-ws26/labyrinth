package edu.mci.labyrinth.server.lobby;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.server.lobby.LoginRejectedException.Reason;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class LobbyTest {

    private final Lobby lobby = new Lobby(4);

    @Test
    @Tag("A-06")
    void givesColorsInJoinOrder() throws LoginRejectedException {
        List<PlayerColor> colors = new ArrayList<>();
        for (String name : List.of("Anna", "Ben", "Carla", "Dana")) {
            colors.add(lobby.join(name).color());
        }

        assertEquals(List.of(PlayerColor.RED, PlayerColor.BLUE, PlayerColor.GREEN,
                PlayerColor.YELLOW), colors);
    }

    @Test
    @Tag("A-06")
    @Tag("A-40")
    void givesFreedColorToNextPlayer() throws LoginRejectedException {
        lobby.join("Anna");
        LobbyMember ben = lobby.join("Ben");
        lobby.join("Carla");

        lobby.leave(ben.playerId());

        assertEquals(PlayerColor.BLUE, lobby.join("Dana").color());
    }

    @Test
    @Tag("A-40")
    void leavingFreesTheName() throws LoginRejectedException {
        LobbyMember anna = lobby.join("Anna");

        assertTrue(lobby.leave(anna.playerId()));

        assertEquals("Anna", lobby.join("Anna").username());
    }

    @Test
    void leavingUnknownPlayerChangesNothing() throws LoginRejectedException {
        lobby.join("Anna");

        assertFalse(lobby.leave("unknown"));
        assertEquals(1, lobby.members().size());
    }

    @Test
    @Tag("F-204")
    void memberGetsUniqueIdAndToken() throws LoginRejectedException {
        LobbyMember anna = lobby.join("Anna");
        LobbyMember ben = lobby.join("Ben");

        assertEquals("Anna", anna.username());
        assertNotEquals(anna.playerId(), ben.playerId());
        assertNotEquals(anna.identifierToken(), ben.identifierToken());
        assertTrue(anna.identifierToken().length() >= 40, "token must be hard to guess");
    }

    @Test
    void keepsMembersInJoinOrder() throws LoginRejectedException {
        lobby.join("Anna");
        LobbyMember ben = lobby.join("Ben");
        lobby.join("Carla");
        lobby.leave(ben.playerId());
        lobby.join("Dana");

        assertEquals(List.of("Anna", "Carla", "Dana"),
                lobby.members().stream().map(LobbyMember::username).toList());
    }

    @Test
    @Tag("A-35")
    void firstPlayerIsAdminAndNextOldestTakesOver() throws LoginRejectedException {
        LobbyMember anna = lobby.join("Anna");
        LobbyMember ben = lobby.join("Ben");

        assertTrue(lobby.isAdmin(anna.playerId()));
        assertFalse(lobby.isAdmin(ben.playerId()));

        lobby.leave(anna.playerId());

        assertTrue(lobby.isAdmin(ben.playerId()));
        assertEquals(ben, lobby.admin().orElseThrow());
    }

    @Test
    @Tag("A-35")
    void emptyLobbyHasNoAdmin() {
        assertTrue(lobby.admin().isEmpty());
        assertFalse(lobby.isAdmin("anyone"));
    }

    @Test
    @Tag("V-16")
    void rejectsPlayerWhenAllSeatsAreTaken() throws LoginRejectedException {
        Lobby small = new Lobby(2);
        small.join("Anna");
        small.join("Ben");

        LoginRejectedException exception =
                assertThrows(LoginRejectedException.class, () -> small.join("Carla"));
        assertEquals(Reason.LOBBY_FULL, exception.reason());
        assertEquals(2, small.members().size());
    }

    @Test
    @Tag("V-16")
    void rejectsLoginWhileGameIsRunning() {
        lobby.setGameRunning(true);

        LoginRejectedException exception =
                assertThrows(LoginRejectedException.class, () -> lobby.join("Anna"));
        assertEquals(Reason.GAME_ALREADY_STARTED, exception.reason());
        assertTrue(lobby.isGameRunning());

        lobby.setGameRunning(false);
        assertFalse(lobby.isGameRunning());
    }

    @Test
    void membersCannotBeModifiedFromOutside() throws LoginRejectedException {
        lobby.join("Anna");

        assertThrows(UnsupportedOperationException.class, () -> lobby.members().clear());
    }

    @Test
    void rejectsSeatCountOutsideTwoToFour() {
        assertThrows(IllegalArgumentException.class, () -> new Lobby(1));
        assertThrows(IllegalArgumentException.class, () -> new Lobby(5));
        assertEquals(3, new Lobby(3).maxPlayers());
    }

    @Test
    @Tag("A-06")
    void simultaneousLoginsNeverShareSeatsOrColors() throws Exception {
        int clients = 50;
        ExecutorService executor = Executors.newFixedThreadPool(clients);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int client = 0; client < clients; client++) {
            String name = "Player" + client;
            results.add(executor.submit(() -> {
                start.await();
                try {
                    lobby.join(name);
                    return true;
                } catch (LoginRejectedException rejected) {
                    return false;
                }
            }));
        }

        start.countDown();
        int joined = 0;
        for (Future<Boolean> result : results) {
            joined += result.get(10, TimeUnit.SECONDS) ? 1 : 0;
        }
        executor.shutdown();

        Set<PlayerColor> colors = lobby.members().stream()
                .map(LobbyMember::color)
                .collect(Collectors.toSet());
        assertEquals(4, joined);
        assertEquals(4, lobby.members().size());
        assertEquals(Set.of(PlayerColor.values()), colors);
    }

    @Test
    @Tag("F-205")
    void informsListenersAboutChanges() throws LoginRejectedException {
        List<Integer> sizes = new ArrayList<>();
        Runnable listener = () -> sizes.add(lobby.members().size());
        lobby.addChangeListener(listener);

        LobbyMember anna = lobby.join("Anna");
        lobby.join("Ben");
        lobby.leave(anna.playerId());
        lobby.leave("unknown");
        lobby.setGameRunning(true);
        lobby.setGameRunning(true);
        lobby.removeChangeListener(listener);
        lobby.setGameRunning(false);

        assertEquals(List.of(1, 2, 1, 1), sizes);
    }
}

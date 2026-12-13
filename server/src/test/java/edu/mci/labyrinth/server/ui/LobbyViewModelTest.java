package edu.mci.labyrinth.server.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.server.lobby.LobbyMember;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Tests the lobby view without a window (F-205, F-206).
 */
class LobbyViewModelTest {

    private static final LobbyMember ANNA = new LobbyMember("p-1", "Anna", PlayerColor.RED, "t1");
    private static final LobbyMember BEN = new LobbyMember("p-2", "Ben", PlayerColor.BLUE, "t2");

    private final AtomicInteger starts = new AtomicInteger();
    private final LobbyViewModel viewModel = new LobbyViewModel(starts::incrementAndGet);

    @Test
    @Tag("F-205")
    void showsPlayersWithFirstAsAdmin() {
        viewModel.update(List.of(ANNA, BEN), false);

        assertEquals(List.of(
                new LobbyRow("Anna", PlayerColor.RED, true, false, true),
                new LobbyRow("Ben", PlayerColor.BLUE, false, false, true)),
                viewModel.players());
    }

    @Test
    @Tag("F-206")
    void cannotStartWithOnePlayer() {
        viewModel.update(List.of(ANNA), false);

        assertFalse(viewModel.canStartProperty().get());
        assertFalse(viewModel.startGame());
        assertEquals(0, starts.get());
        assertEquals("Warte auf Spieler (1 von mindestens 2)", viewModel.statusProperty().get());
    }

    @Test
    @Tag("F-206")
    void startsWithTwoPlayers() {
        viewModel.update(List.of(ANNA, BEN), false);

        assertTrue(viewModel.canStartProperty().get());
        assertEquals("2 Spieler bereit", viewModel.statusProperty().get());
        assertTrue(viewModel.startGame());
        assertEquals(1, starts.get());
    }

    @Test
    @Tag("F-206")
    void cannotStartWhileGameRuns() {
        viewModel.update(List.of(ANNA, BEN), true);

        assertFalse(viewModel.canStartProperty().get());
        assertEquals("Partie läuft", viewModel.statusProperty().get());
    }

    @Test
    void startsEmpty() {
        assertEquals(List.of(), viewModel.players());
        assertFalse(viewModel.canStartProperty().get());
    }
}

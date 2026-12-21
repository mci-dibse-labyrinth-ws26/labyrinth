package edu.mci.labyrinth.client.testdata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Tile;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class SampleDataTest {

    private static final List<PlayerColor> TWO_PLAYERS = List.of(PlayerColor.RED, PlayerColor.BLUE);

    @Test
    @Tag("F-305")
    void createsTheSameGameEveryTime() {
        GameConfig config = new GameConfig(7, 7, 2, 6);

        assertEquals(SampleData.gameSetup(config, TWO_PLAYERS),
                SampleData.gameSetup(config, TWO_PLAYERS));
    }

    @Test
    @Tag("F-305")
    void placesBonusesOnTheSampleBoard() {
        GameSetup setup = SampleData.gameSetup(new GameConfig(7, 7, 2, 6), TWO_PLAYERS);

        long bonuses = Arrays.stream(setup.board().tiles())
                .flatMap(Arrays::stream)
                .map(Tile::bonus)
                .filter(Objects::nonNull)
                .count();
        assertEquals(2, bonuses);
    }

    @Test
    @Tag("F-305")
    void createsTheLargestBoard() {
        GameSetup setup = SampleData.gameSetup(new GameConfig(15, 15, 4, 6),
                List.of(PlayerColor.values()));

        assertEquals(15, setup.board().rows());
        assertEquals(15, setup.board().cols());
    }

    @Test
    @Tag("F-302")
    void namesDirectServersByTheirAddress() {
        ServerEntry server = ServerEntry.direct("192.168.0.5", 9000);

        assertEquals("192.168.0.5:9000", server.name());
        assertEquals(server.name(), server.address());
        assertEquals(ServerEntry.DIRECT_STATUS, server.status());
    }

    @Test
    @Tag("F-302")
    void rejectsPortsOutOfRange() {
        assertThrows(IllegalArgumentException.class, () -> ServerEntry.direct("localhost", 0));
        assertThrows(IllegalArgumentException.class, () -> ServerEntry.direct("localhost", 65_536));
    }
}

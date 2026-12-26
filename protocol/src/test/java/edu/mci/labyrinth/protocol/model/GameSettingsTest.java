package edu.mci.labyrinth.protocol.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GameSettingsTest {

    private static final String JSON = """
        {
          "boardSize": {
            "rows": 7,
            "cols": 9
          },
          "maxPlayers": 4,
          "treasureCardCount": 6,
          "gameDurationInSeconds": 1800,
          "turnTimeoutInSeconds": 30,
          "bonusSpawnInterval": 3
        }
        """;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    @Tag("M-09")
    void convertsGameSettingsInBothDirections() throws Exception {
        GameSettings expected = new GameSettings(new BoardSize(7, 9), 4, 6, 1800, 30, 3);

        // Verify JSON to Java.
        assertEquals(expected, mapper.readValue(JSON, GameSettings.class));

        // Verify Java to JSON, independently of formatting and field order.
        assertEquals(mapper.readTree(JSON), mapper.valueToTree(expected));
    }

    @ParameterizedTest
    @Tag("M-09")
    @ValueSource(strings = {
        "boardSize",
        "maxPlayers",
        "treasureCardCount",
        "gameDurationInSeconds",
        "turnTimeoutInSeconds",
        "bonusSpawnInterval"
    })
    void rejectsAMissingSetting(String field) throws Exception {
        ObjectNode settings = (ObjectNode) mapper.readTree(JSON);
        settings.remove(field);

        assertThrows(
            JsonProcessingException.class,
            () -> mapper.treeToValue(settings, GameSettings.class)
        );
    }

    @ParameterizedTest
    @Tag("M-09")
    @ValueSource(strings = {"rows", "cols"})
    void rejectsAMissingBoardDimension(String field) throws Exception {
        ObjectNode settings = (ObjectNode) mapper.readTree(JSON);
        ((ObjectNode) settings.get("boardSize")).remove(field);

        assertThrows(
            JsonProcessingException.class,
            () -> mapper.treeToValue(settings, GameSettings.class)
        );
    }

    @Test
    @Tag("M-09")
    void rejectsANullBoardSize() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new GameSettings(null, 4, 6, 1800, 30, 3)
        );
    }
}

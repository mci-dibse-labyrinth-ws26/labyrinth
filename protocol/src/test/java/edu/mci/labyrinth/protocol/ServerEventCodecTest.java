package edu.mci.labyrinth.protocol;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import edu.mci.labyrinth.protocol.codec.InvalidMessageException;
import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.event.AchievementCatalogMessage;
import edu.mci.labyrinth.protocol.message.event.AchievementUnlockedMessage;
import edu.mci.labyrinth.protocol.message.event.BonusCollectedMessage;
import edu.mci.labyrinth.protocol.message.event.BonusSpawnedMessage;
import edu.mci.labyrinth.protocol.message.event.BonusUsedMessage;
import edu.mci.labyrinth.protocol.message.event.ConnectAckMessage;
import edu.mci.labyrinth.protocol.message.event.ErrorMessage;
import edu.mci.labyrinth.protocol.message.event.GameOverMessage;
import edu.mci.labyrinth.protocol.message.event.GameStartedMessage;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.message.event.LobbySettingsMessage;
import edu.mci.labyrinth.protocol.message.event.LobbyStateMessage;
import edu.mci.labyrinth.protocol.message.event.NextTreasureMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerDisconnectedMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.message.event.RematchStatusMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import edu.mci.labyrinth.protocol.message.event.TimeoutWarningMessage;
import edu.mci.labyrinth.protocol.message.event.TreasureFoundMessage;
import edu.mci.labyrinth.protocol.model.Board;
import edu.mci.labyrinth.protocol.model.BoardSize;
import edu.mci.labyrinth.protocol.model.BonusType;
import edu.mci.labyrinth.protocol.model.Coordinates;
import edu.mci.labyrinth.protocol.model.CurrentTurnInfo;
import edu.mci.labyrinth.protocol.model.Direction;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.GameOverReason;
import edu.mci.labyrinth.protocol.model.GamePlayer;
import edu.mci.labyrinth.protocol.model.GameSettingLimit;
import edu.mci.labyrinth.protocol.model.GameSettings;
import edu.mci.labyrinth.protocol.model.GameStats;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import edu.mci.labyrinth.protocol.model.PlayerDisconnectedReason;
import edu.mci.labyrinth.protocol.model.Push;
import edu.mci.labyrinth.protocol.model.RankingEntry;
import edu.mci.labyrinth.protocol.model.ScoreBreakdown;
import edu.mci.labyrinth.protocol.model.Tile;
import edu.mci.labyrinth.protocol.model.Treasure;
import edu.mci.labyrinth.protocol.model.TurnState;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/*
 * Tests for the server events of protocol standard 4.0.0.
 *
 * Unless marked otherwise, every JSON text block is copied unchanged from
 * Synpex/lab-protocol, api/asyncapi.yaml at commit
 * 7c0291c (info.version 4.0.0),
 * components.messages.<TYPE>.examples, named in the comment above it.
 */
class ServerEventCodecTest {

    private final MessageCodec codec = new MessageCodec();

    // Fails on duplicate keys, so a field written twice cannot hide in the tree.
    private final ObjectMapper mapper = JsonMapper.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .build();

    @Test
    @Tag("M-09")
    @Tag("A-46")
    void convertsServerInfoMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: SERVER_INFO, example "server_info".
        String json = """
        {
          "type": "SERVER_INFO",
          "data": {
            "serverVersion": "2.0.0",
            "serverTime": "2026-09-15T18:00:00Z",
            "motd": "Willkommen am MCI Labyrinth Server!"
          }
        }
        """;

        ServerInfoMessage expected = new ServerInfoMessage(
            new ServerInfoMessage.Data(
                "2.0.0",
                "2026-09-15T18:00:00Z",
                "Willkommen am MCI Labyrinth Server!"
            )
        );

        assertRoundTrip(json, ServerInfoMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsConnectAckMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: CONNECT_ACK, example "connect_ack".
        String json = """
        {
          "type": "CONNECT_ACK",
          "data": {
            "playerId": "p-101",
            "username": "Alice",
            "playerColor": "RED",
            "isAdmin": true,
            "identifierToken": "token-98f2-4bc1-912a"
          }
        }
        """;

        ConnectAckMessage expected = new ConnectAckMessage(
            new ConnectAckMessage.Data(
                "p-101",
                "Alice",
                PlayerColor.RED,
                true,
                "token-98f2-4bc1-912a"
            )
        );

        assertRoundTrip(json, ConnectAckMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsLobbySettingsMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: LOBBY_SETTINGS, example "lobby_settings".
        String json = """
        {
          "type": "LOBBY_SETTINGS",
          "data": {
            "settings": {
              "boardSize": {
                "rows": 7,
                "cols": 7
              },
              "maxPlayers": 4,
              "treasureCardCount": 6,
              "gameDurationInSeconds": 1800,
              "turnTimeoutInSeconds": 30,
              "bonusSpawnInterval": 3
            },
            "defaults": {
              "boardSize": {
                "rows": 7,
                "cols": 7
              },
              "maxPlayers": 4,
              "treasureCardCount": 6,
              "gameDurationInSeconds": 0,
              "turnTimeoutInSeconds": 30,
              "bonusSpawnInterval": 3
            },
            "limits": {
              "boardSize": {"minimum": 3, "maximum": 15},
              "maxPlayers": {"minimum": 2, "maximum": 4},
              "treasureCardCount": {"minimum": 0, "maximum": 24},
              "gameDurationInSeconds": {"minimum": 0},
              "turnTimeoutInSeconds": {"minimum": 0},
              "bonusSpawnInterval": {"minimum": 0}
            }
          }
        }
        """;

        LobbySettingsMessage expected = new LobbySettingsMessage(
            new LobbySettingsMessage.Data(
                new GameSettings(new BoardSize(7, 7), 4, 6, 1800, 30, 3),
                new GameSettings(new BoardSize(7, 7), 4, 6, 0, 30, 3),
                Map.of(
                    "boardSize", new GameSettingLimit(3, 15),
                    "maxPlayers", new GameSettingLimit(2, 4),
                    "treasureCardCount", new GameSettingLimit(0, 24),
                    "gameDurationInSeconds", new GameSettingLimit(0, null),
                    "turnTimeoutInSeconds", new GameSettingLimit(0, null),
                    "bonusSpawnInterval", new GameSettingLimit(0, null)
                )
            )
        );

        assertRoundTrip(json, LobbySettingsMessage.class, expected);
    }

    @ParameterizedTest
    @Tag("M-09")
    @ValueSource(strings = {
        "\"defaults\":%s,\"limits\":{}",
        "\"settings\":%s,\"limits\":{}",
        "\"settings\":%1$s,\"defaults\":%1$s",
        "\"settings\":null,\"defaults\":%s,\"limits\":{}",
        "\"settings\":%s,\"defaults\":null,\"limits\":{}",
        "\"settings\":%1$s,\"defaults\":%1$s,\"limits\":null",
        "\"settings\":%1$s,\"defaults\":%1$s,\"limits\":{\"maxPlayers\":null}"
    })
    void rejectsIncompleteLobbySettings(String fields) {
        String settings = "{\"boardSize\":{\"rows\":7,\"cols\":7},\"maxPlayers\":4,"
            + "\"treasureCardCount\":6,\"gameDurationInSeconds\":1800,"
            + "\"turnTimeoutInSeconds\":30,\"bonusSpawnInterval\":3}";
        String json = "{\"type\":\"LOBBY_SETTINGS\",\"data\":{"
            + fields.formatted(settings) + "}}";

        assertThrows(
            InvalidMessageException.class,
            () -> codec.decode(json)
        );
    }

    @Test
    @Tag("M-09")
    void convertsLobbyStateMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: LOBBY_STATE, example "lobby_state".
        String json = """
        {
          "type": "LOBBY_STATE",
          "data": {
            "players": [
              {
                "playerId": "p-101",
                "username": "Alice",
                "playerColor": "RED",
                "isConnected": true,
                "isAiControlled": false,
                "isAdmin": true
              },
              {
                "playerId": "p-102",
                "username": "Bob",
                "playerColor": "BLUE",
                "isConnected": true,
                "isAiControlled": false,
                "isAdmin": false
              }
            ],
            "canStart": true
          }
        }
        """;

        LobbyStateMessage expected = new LobbyStateMessage(
            new LobbyStateMessage.Data(
                List.of(
                    new LobbyPlayer("p-101", "Alice", PlayerColor.RED, true, false, true),
                    new LobbyPlayer("p-102", "Bob", PlayerColor.BLUE, false, false, true)
                ),
                true
            )
        );

        assertRoundTrip(json, LobbyStateMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsGameStartedMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: GAME_STARTED, example "game_started".
        String json = """
        {
          "type": "GAME_STARTED",
          "data": {
            "rows": 3,
            "cols": 3,
            "gameEndTime": "2026-09-15T19:00:00Z",
            "spareTile": {
              "entrances": ["UP", "RIGHT"],
              "rotation": 0,
              "treasure": null,
              "bonus": null,
              "isFixed": false
            }
          }
        }
        """;

        GameStartedMessage expected = new GameStartedMessage(
            new GameStartedMessage.Data(
                3,
                3,
                "2026-09-15T19:00:00Z",
                looseTile()
            )
        );

        assertRoundTrip(json, GameStartedMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsNextTreasureMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: NEXT_TREASURE, example "next_treasure".
        String json = """
        {
          "type": "NEXT_TREASURE",
          "data": {
            "treasureId": 4,
            "remainingTreasureCount": 5
          }
        }
        """;

        NextTreasureMessage expected = new NextTreasureMessage(
            new NextTreasureMessage.Data(4, 5)
        );

        assertRoundTrip(json, NextTreasureMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    @Tag("F-314")
    void convertsReturnHomeNextTreasureMessageInBothDirections()
        throws Exception {

        // AsyncAPI 4.0.0: NEXT_TREASURE, example "return_home".
        String json = """
        {
          "type": "NEXT_TREASURE",
          "data": {
            "treasureId": null,
            "remainingTreasureCount": 0
          }
        }
        """;

        NextTreasureMessage expected = new NextTreasureMessage(
            new NextTreasureMessage.Data(null, 0)
        );

        assertRoundTrip(json, NextTreasureMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsGameStateUpdateMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: GAME_STATE_UPDATE, example "push_twice_active".
        String json = """
        {
          "type": "GAME_STATE_UPDATE",
          "data": {
            "board": {
              "rows": 3,
              "cols": 3,
              "tiles": [
                [
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": true
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": false
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": true
                  }
                ],
                [
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": false
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": {
                      "id": 4
                    },
                    "bonus": null,
                    "isFixed": false
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": false
                  }
                ],
                [
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": true
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": false
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": true
                  }
                ]
              ],
              "spareTile": {
                "entrances": ["UP", "RIGHT"],
                "rotation": 0,
                "treasure": null,
                "bonus": null,
                "isFixed": false
              }
            },
            "players": [
              {
                "playerId": "p-101",
                "username": "Alice",
                "playerColor": "RED",
                "currentPosition": {
                  "row": 0,
                  "column": 0
                },
                "homePosition": {
                  "row": 0,
                  "column": 0
                },
                "remainingTreasureCount": 6,
                "availableBonuses": [],
                "isConnected": true,
                "hasLeft": false,
                "isAiControlled": false
              },
              {
                "playerId": "p-102",
                "username": "Bob",
                "playerColor": "BLUE",
                "currentPosition": null,
                "homePosition": {
                  "row": 2,
                  "column": 2
                },
                "remainingTreasureCount": 6,
                "availableBonuses": [],
                "isConnected": false,
                "hasLeft": true,
                "isAiControlled": false
              }
            ],
            "currentTurnInfo": {
              "activePlayerId": "p-101",
              "turnState": "WAITING_FOR_PUSH",
              "turnEndTime": "2026-09-15T18:02:30Z",
              "reachablePositions": [],
              "activeBonus": "PUSH_TWICE",
              "remainingPushes": 2
            }
          }
        }
        """;

        assertRoundTrip(
            json,
            GameStateUpdateMessage.class,
            exampleGameState(TurnState.WAITING_FOR_PUSH, BonusType.PUSH_TWICE, 2, true)
        );
    }

    @Test
    @Tag("M-09")
    void convertsBonusPhaseGameStateUpdateMessageInBothDirections()
        throws Exception {

        // AsyncAPI 4.0.0: GAME_STATE_UPDATE, example "game_state_update".
        String json = """
        {
          "type": "GAME_STATE_UPDATE",
          "data": {
            "board": {
              "rows": 3,
              "cols": 3,
              "tiles": [
                [
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": true
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": false
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": true
                  }
                ],
                [
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": false
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": {
                      "id": 4
                    },
                    "bonus": null,
                    "isFixed": false
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": false
                  }
                ],
                [
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": true
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": false
                  },
                  {
                    "entrances": ["UP", "RIGHT"],
                    "rotation": 0,
                    "treasure": null,
                    "bonus": null,
                    "isFixed": true
                  }
                ]
              ],
              "spareTile": {
                "entrances": ["UP", "RIGHT"],
                "rotation": 0,
                "treasure": null,
                "bonus": null,
                "isFixed": false
              }
            },
            "players": [
              {
                "playerId": "p-101",
                "username": "Alice",
                "playerColor": "RED",
                "currentPosition": {
                  "row": 0,
                  "column": 0
                },
                "homePosition": {
                  "row": 0,
                  "column": 0
                },
                "remainingTreasureCount": 6,
                "availableBonuses": [],
                "isConnected": true,
                "hasLeft": false,
                "isAiControlled": false
              },
              {
                "playerId": "p-102",
                "username": "Bob",
                "playerColor": "BLUE",
                "currentPosition": {
                  "row": 2,
                  "column": 2
                },
                "homePosition": {
                  "row": 2,
                  "column": 2
                },
                "remainingTreasureCount": 6,
                "availableBonuses": [],
                "isConnected": true,
                "hasLeft": false,
                "isAiControlled": false
              }
            ],
            "currentTurnInfo": {
              "activePlayerId": "p-101",
              "turnState": "WAITING_FOR_BONUS_USE",
              "turnEndTime": "2026-09-15T18:02:30Z",
              "reachablePositions": [],
              "activeBonus": null,
              "remainingPushes": 1
            }
          }
        }
        """;

        assertRoundTrip(
            json,
            GameStateUpdateMessage.class,
            exampleGameState(TurnState.WAITING_FOR_BONUS_USE, null, 1, false)
        );
    }

    @Test
    @Tag("M-09")
    void convertsBonusSpawnedMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: BONUS_SPAWNED, example "bonus_spawned".
        String json = """
        {
          "type": "BONUS_SPAWNED",
          "data": {
            "bonusId": "b-77",
            "bonusType": "BEAM",
            "position": {
              "row": 3,
              "column": 5
            }
          }
        }
        """;

        BonusSpawnedMessage expected = new BonusSpawnedMessage(
            new BonusSpawnedMessage.Data(
                "b-77",
                BonusType.BEAM,
                new Coordinates(3, 5)
            )
        );

        assertRoundTrip(json, BonusSpawnedMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsBonusCollectedMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: BONUS_COLLECTED, example "bonus_collected".
        String json = """
        {
          "type": "BONUS_COLLECTED",
          "data": {
            "playerId": "p-101",
            "bonusId": "b-77",
            "bonusType": "BEAM"
          }
        }
        """;

        BonusCollectedMessage expected = new BonusCollectedMessage(
            new BonusCollectedMessage.Data("p-101", "b-77", BonusType.BEAM)
        );

        assertRoundTrip(json, BonusCollectedMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsBeamBonusUsedMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: BONUS_USED, example "beam".
        String json = """
        {
          "type": "BONUS_USED",
          "data": {
            "playerId": "p-101",
            "bonusType": "BEAM",
            "details": {
              "targetCoordinates": {
                "row": 5,
                "column": 2
              }
            }
          }
        }
        """;

        BonusUsedMessage expected = new BonusUsedMessage(
            new BonusUsedMessage.BeamData(
                "p-101",
                new BonusUsedMessage.BeamDetails(new Coordinates(5, 2))
            )
        );

        assertRoundTrip(json, BonusUsedMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsSwapBonusUsedMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: BONUS_USED, example "swap".
        String json = """
        {
          "type": "BONUS_USED",
          "data": {
            "playerId": "p-101",
            "bonusType": "SWAP",
            "details": {
              "swappedWithPlayerId": "p-102"
            }
          }
        }
        """;

        BonusUsedMessage expected = new BonusUsedMessage(
            new BonusUsedMessage.SwapData(
                "p-101",
                new BonusUsedMessage.SwapDetails("p-102")
            )
        );

        assertRoundTrip(json, BonusUsedMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsPushFixedBonusUsedMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: BONUS_USED, example "push_fixed".
        String json = """
        {
          "type": "BONUS_USED",
          "data": {
            "playerId": "p-101",
            "bonusType": "PUSH_FIXED",
            "details": {
              "rowIndex": 0,
              "columnIndex": 2,
              "rotation": 2,
              "direction": "DOWN"
            }
          }
        }
        """;

        BonusUsedMessage expected = new BonusUsedMessage(
            new BonusUsedMessage.PushFixedData(
                "p-101",
                new Push(0, 2, 2, Direction.DOWN)
            )
        );

        assertRoundTrip(json, BonusUsedMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsPushTwiceBonusUsedMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: BONUS_USED, example "push_twice".
        String json = """
        {
          "type": "BONUS_USED",
          "data": {
            "playerId": "p-101",
            "bonusType": "PUSH_TWICE",
            "details": {
              "pushes": [
                {
                  "rowIndex": 1,
                  "columnIndex": 0,
                  "rotation": 1,
                  "direction": "RIGHT"
                },
                {
                  "rowIndex": 0,
                  "columnIndex": 3,
                  "rotation": 0,
                  "direction": "DOWN"
                }
              ]
            }
          }
        }
        """;

        BonusUsedMessage expected = new BonusUsedMessage(
            new BonusUsedMessage.PushTwiceData(
                "p-101",
                new BonusUsedMessage.PushTwiceDetails(List.of(
                    new Push(1, 0, 1, Direction.RIGHT),
                    new Push(0, 3, 0, Direction.DOWN)
                ))
            )
        );

        assertRoundTrip(json, BonusUsedMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsTreasureFoundMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: TREASURE_FOUND, example "treasure_found".
        String json = """
        {
          "type": "TREASURE_FOUND",
          "data": {
            "playerId": "p-101",
            "treasureId": 4,
            "pointsAwarded": 20
          }
        }
        """;

        TreasureFoundMessage expected = new TreasureFoundMessage(
            new TreasureFoundMessage.Data("p-101", 4, 20)
        );

        assertRoundTrip(json, TreasureFoundMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsPlayerUpdatedMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: PLAYER_UPDATED, example "player_updated".
        String json = """
        {
          "type": "PLAYER_UPDATED",
          "data": {
            "playerId": "p-101",
            "isAiControlled": true,
            "isConnected": true
          }
        }
        """;

        PlayerUpdatedMessage expected = new PlayerUpdatedMessage(
            new PlayerUpdatedMessage.Data("p-101", true, true)
        );

        assertRoundTrip(json, PlayerUpdatedMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    @Tag("F-314")
    void convertsConnectionLostPlayerUpdatedMessageInBothDirections()
        throws Exception {

        // AsyncAPI 4.0.0: PLAYER_UPDATED, example "connection-lost".
        String json = """
        {
          "type": "PLAYER_UPDATED",
          "data": {
            "playerId": "p-101",
            "isConnected": false
          }
        }
        """;

        PlayerUpdatedMessage expected = new PlayerUpdatedMessage(
            new PlayerUpdatedMessage.Data("p-101", null, false)
        );

        assertRoundTrip(json, PlayerUpdatedMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsAchievementCatalogMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: ACHIEVEMENT_CATALOG, example "achievement_catalog".
        String json = """
        {
          "type": "ACHIEVEMENT_CATALOG",
          "data": {
            "achievements": [
              {
                "achievement": "RUNNER",
                "description": "Most steps taken during the game"
              },
              {
                "achievement": "PUSHER",
                "description": "Most pushes during the game, including bonus pushes"
              }
            ]
          }
        }
        """;

        AchievementCatalogMessage expected = new AchievementCatalogMessage(
            new AchievementCatalogMessage.Data(
                List.of(
                    new AchievementCatalogMessage.Achievement(
                        "RUNNER",
                        "Most steps taken during the game"
                    ),
                    new AchievementCatalogMessage.Achievement(
                        "PUSHER",
                        "Most pushes during the game, including bonus pushes"
                    )
                )
            )
        );

        assertRoundTrip(json, AchievementCatalogMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsEmptyAchievementCatalogInBothDirections() throws Exception {
        String json = """
        {"type":"ACHIEVEMENT_CATALOG","data":{"achievements":[]}}
        """;

        AchievementCatalogMessage expected = new AchievementCatalogMessage(
            new AchievementCatalogMessage.Data(List.of())
        );

        assertRoundTrip(json, AchievementCatalogMessage.class, expected);
    }

    @ParameterizedTest
    @Tag("M-09")
    @ValueSource(strings = {
        """
        {"type":"ACHIEVEMENT_CATALOG"}
        """,
        """
        {"type":"ACHIEVEMENT_CATALOG","data":null}
        """,
        """
        {"type":"ACHIEVEMENT_CATALOG","data":{}}
        """,
        """
        {"type":"ACHIEVEMENT_CATALOG","data":{"achievements":null}}
        """,
        """
        {"type":"ACHIEVEMENT_CATALOG","data":{"achievements":[null]}}
        """,
        """
        {"type":"ACHIEVEMENT_CATALOG","data":{"achievements":[{"description":"Most steps"}]}}
        """,
        """
        {"type":"ACHIEVEMENT_CATALOG","data":{"achievements":[{"achievement":"RUNNER"}]}}
        """,
        """
        {"type":"ACHIEVEMENT_CATALOG","data":{"achievements":[{"achievement":null,"description":"Most steps"}]}}
        """,
        """
        {"type":"ACHIEVEMENT_CATALOG","data":{"achievements":[{"achievement":"RUNNER","description":null}]}}
        """
    })
    void rejectsIncompleteAchievementCatalog(String json) {
        assertThrows(
            InvalidMessageException.class,
            () -> codec.decode(json)
        );
    }

    @Test
    @Tag("M-09")
    void convertsAchievementUnlockedMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: ACHIEVEMENT_UNLOCKED, example "achievement_unlocked".
        String json = """
        {
          "type": "ACHIEVEMENT_UNLOCKED",
          "data": {
            "playerId": "p-101",
            "achievement": "RUNNER",
            "description": "Most steps taken during the game",
            "points": 15
          }
        }
        """;

        AchievementUnlockedMessage expected = new AchievementUnlockedMessage(
            new AchievementUnlockedMessage.Data(
                "p-101",
                "RUNNER",
                "Most steps taken during the game",
                15
            )
        );

        assertRoundTrip(json, AchievementUnlockedMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsTimeoutWarningMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: TIMEOUT_WARNING, example "timeout_warning".
        String json = """
        {
          "type": "TIMEOUT_WARNING",
          "data": {
            "playerId": "p-102",
            "countdownSeconds": 3
          }
        }
        """;

        TimeoutWarningMessage expected = new TimeoutWarningMessage(
            new TimeoutWarningMessage.Data("p-102", 3)
        );

        assertRoundTrip(json, TimeoutWarningMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsPlayerDisconnectedMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: PLAYER_DISCONNECTED, example "player_disconnected".
        String json = """
        {
          "type": "PLAYER_DISCONNECTED",
          "data": {
            "playerId": "p-102",
            "reason": "TIMEOUT"
          }
        }
        """;

        PlayerDisconnectedMessage expected = new PlayerDisconnectedMessage(
            new PlayerDisconnectedMessage.Data("p-102", PlayerDisconnectedReason.TIMEOUT)
        );

        assertRoundTrip(json, PlayerDisconnectedMessage.class, expected);
    }

    @ParameterizedTest
    @Tag("M-09")
    @EnumSource(PlayerDisconnectedReason.class)
    void convertsEveryPlayerDisconnectedReason(PlayerDisconnectedReason reason) throws Exception {
        String json = """
        {"type":"PLAYER_DISCONNECTED","data":{"playerId":"p-102","reason":"%s"}}
        """.formatted(reason.name());

        PlayerDisconnectedMessage expected = new PlayerDisconnectedMessage(
            new PlayerDisconnectedMessage.Data("p-102", reason)
        );

        assertRoundTrip(json, PlayerDisconnectedMessage.class, expected);
    }

    @ParameterizedTest
    @Tag("M-09")
    @EnumSource(GameOverReason.class)
    void convertsEveryGameOverReason(GameOverReason reason) throws Exception {
        String json = """
        {"type":"GAME_OVER","data":{"reason":"%s","winnerPlayerId":"p-101","ranking":[]}}
        """.formatted(reason.name());

        GameOverMessage expected = new GameOverMessage(
            new GameOverMessage.Data(reason, "p-101", List.of())
        );

        assertRoundTrip(json, GameOverMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void definesExactlyTheReasonsOfTheStandard() {
        assertEquals(
            List.of("HOME_REACHED_ALL_TREASURES", "TIME_UP", "TOO_FEW_PLAYERS"),
            Arrays.stream(GameOverReason.values()).map(GameOverReason::name).toList()
        );
        assertEquals(
            List.of("TIMEOUT", "LEFT", "PROTOCOL_VIOLATION"),
            Arrays.stream(PlayerDisconnectedReason.values())
                .map(PlayerDisconnectedReason::name)
                .toList()
        );
    }

    @Test
    @Tag("M-09")
    void convertsGameOverMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: GAME_OVER, example "game_over".
        String json = """
        {
          "type": "GAME_OVER",
          "data": {
            "reason": "HOME_REACHED_ALL_TREASURES",
            "winnerPlayerId": "p-101",
            "ranking": [
              {
                "rank": 1,
                "playerId": "p-101",
                "username": "Alice",
                "totalScore": 135,
                "isConnected": true,
                "hasLeft": false,
                "scoreBreakdown": {
                  "treasurePoints": 120,
                  "achievementPoints": 15
                },
                "stats": {
                  "stepsTaken": 48,
                  "tilesPushed": 16,
                  "treasuresCollected": 6,
                  "blockedPaths": 8,
                  "achievements": ["RUNNER", "PUSHER"]
                }
              },
              {
                "rank": 2,
                "playerId": "p-102",
                "username": "Bob",
                "totalScore": 40,
                "isConnected": false,
                "hasLeft": true,
                "scoreBreakdown": {
                  "treasurePoints": 40,
                  "achievementPoints": 0
                },
                "stats": {
                  "stepsTaken": 21,
                  "tilesPushed": 7,
                  "treasuresCollected": 2,
                  "blockedPaths": 1,
                  "achievements": []
                }
              }
            ]
          }
        }
        """;

        GameOverMessage expected = new GameOverMessage(
            new GameOverMessage.Data(
                GameOverReason.HOME_REACHED_ALL_TREASURES,
                "p-101",
                List.of(
                    new RankingEntry(
                        1,
                        "p-101",
                        "Alice",
                        135,
                        new GameStats(48, 16, 6, 8, List.of("RUNNER", "PUSHER")),
                        true,
                        false,
                        new ScoreBreakdown(120, 15)
                    ),
                    new RankingEntry(
                        2,
                        "p-102",
                        "Bob",
                        40,
                        new GameStats(21, 7, 2, 1, List.of()),
                        false,
                        true,
                        new ScoreBreakdown(40, 0)
                    )
                )
            )
        );

        assertRoundTrip(json, GameOverMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsRematchStatusMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: REMATCH_STATUS, example "rematch_status".
        String json = """
        {
          "type": "REMATCH_STATUS",
          "data": {
            "readyPlayerIds": ["p-101"],
            "timeoutSecondsRemaining": 10,
            "isOpenForNewPlayers": false
          }
        }
        """;

        RematchStatusMessage expected = new RematchStatusMessage(
            new RematchStatusMessage.Data(List.of("p-101"), 10, false)
        );

        assertRoundTrip(json, RematchStatusMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void convertsErrorMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: ERROR, example "error".
        String json = """
        {
          "type": "ERROR",
          "data": {
            "errorCode": "TARGET_UNREACHABLE",
            "message": "Zielfeld ist über offene Pfade nicht erreichbar.",
            "correlationType": "MOVE_FIGURE"
          }
        }
        """;

        ErrorMessage expected = new ErrorMessage(
            new ErrorMessage.Data(
                ErrorCode.TARGET_UNREACHABLE,
                "MOVE_FIGURE",
                "Zielfeld ist über offene Pfade nicht erreichbar."
            )
        );

        assertRoundTrip(json, ErrorMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    @Tag("F-314")
    void convertsErrorMessageWithoutMessageInBothDirections() throws Exception {
        // AsyncAPI 4.0.0: ERROR, example "diagram-without-message".
        String json = """
        {
          "type": "ERROR",
          "data": {
            "errorCode": "NOT_YOUR_TURN",
            "correlationType": "PUSH_TILE"
          }
        }
        """;

        ErrorMessage expected = new ErrorMessage(
            new ErrorMessage.Data(ErrorCode.NOT_YOUR_TURN, "PUSH_TILE", null)
        );

        assertRoundTrip(json, ErrorMessage.class, expected);
    }

    @Test
    @Tag("M-09")
    void registersEveryServerEventOfTheStandard() {
        // The send operations of the AsyncAPI, in the order of the standard.
        Map<String, Class<? extends Message>> expected = Map.ofEntries(
            Map.entry("SERVER_INFO", ServerInfoMessage.class),
            Map.entry("CONNECT_ACK", ConnectAckMessage.class),
            Map.entry("LOBBY_SETTINGS", LobbySettingsMessage.class),
            Map.entry("LOBBY_STATE", LobbyStateMessage.class),
            Map.entry("GAME_STARTED", GameStartedMessage.class),
            Map.entry("NEXT_TREASURE", NextTreasureMessage.class),
            Map.entry("GAME_STATE_UPDATE", GameStateUpdateMessage.class),
            Map.entry("BONUS_SPAWNED", BonusSpawnedMessage.class),
            Map.entry("BONUS_COLLECTED", BonusCollectedMessage.class),
            Map.entry("BONUS_USED", BonusUsedMessage.class),
            Map.entry("ACHIEVEMENT_CATALOG", AchievementCatalogMessage.class),
            Map.entry("TREASURE_FOUND", TreasureFoundMessage.class),
            Map.entry("PLAYER_UPDATED", PlayerUpdatedMessage.class),
            Map.entry("ACHIEVEMENT_UNLOCKED", AchievementUnlockedMessage.class),
            Map.entry("TIMEOUT_WARNING", TimeoutWarningMessage.class),
            Map.entry("PLAYER_DISCONNECTED", PlayerDisconnectedMessage.class),
            Map.entry("GAME_OVER", GameOverMessage.class),
            Map.entry("REMATCH_STATUS", RematchStatusMessage.class),
            Map.entry("ERROR", ErrorMessage.class)
        );

        Map<String, Class<?>> registered = Arrays
            .stream(Message.class.getAnnotation(JsonSubTypes.class).value())
            .collect(Collectors.toMap(JsonSubTypes.Type::name, JsonSubTypes.Type::value));

        expected.forEach((type, messageClass) ->
            assertEquals(messageClass, registered.get(type), type)
        );
    }

    @Test
    @Tag("F-314")
    void writesExplicitNullsAfterLastTreasure() throws Exception {
        NextTreasureMessage message = new NextTreasureMessage(
            new NextTreasureMessage.Data(null, 0)
        );

        JsonNode data = mapper.readTree(codec.encode(message)).get("data");

        assertTrue(data.has("treasureId"));
        assertTrue(data.get("treasureId").isNull());
        assertEquals(0, data.get("remainingTreasureCount").asInt());
        assertEquals(2, data.size());
    }

    @Test
    @Tag("F-314")
    void rejectsNextTreasureWithoutTreasureId() {
        // treasureId may be null, but it must not be missing.
        String json = """
        {"type":"NEXT_TREASURE","data":{"remainingTreasureCount":0}}
        """;

        assertThrows(
            InvalidMessageException.class,
            () -> codec.decode(json)
        );
    }

    @Test
    @Tag("F-314")
    void omitsMissingOptionalFields() throws Exception {
        JsonNode playerUpdated = mapper.readTree(codec.encode(
            new PlayerUpdatedMessage(
                new PlayerUpdatedMessage.Data("p-101", null, null)
            )
        )).get("data");

        assertEquals(Set.of("playerId"), fieldNamesOf(playerUpdated));

        JsonNode error = mapper.readTree(codec.encode(
            new ErrorMessage(
                new ErrorMessage.Data(ErrorCode.NOT_YOUR_TURN, "PUSH_TILE", null)
            )
        )).get("data");

        assertEquals(Set.of("errorCode", "correlationType"), fieldNamesOf(error));

        JsonNode board = mapper.readTree(codec.encode(
            exampleGameState(TurnState.WAITING_FOR_PUSH, null, 1, false)
        )).get("data").get("board");

        assertFalse(board.has("lastPush"));
        assertEquals(Set.of("rows", "cols", "tiles", "spareTile"), fieldNamesOf(board));
    }

    @Test
    @Tag("M-09")
    @Tag("F-314")
    void convertsBoardWithLastPushInBothDirections() throws Exception {
        // Not an AsyncAPI example: no example of 4.0.0 contains lastPush.
        // Built from the schemas Board and Push.
        String json = """
        {
          "rows": 3,
          "cols": 3,
          "tiles": [
            [
              {"entrances": ["UP", "RIGHT"], "rotation": 0, "treasure": null, "bonus": null, "isFixed": true},
              {"entrances": ["UP", "RIGHT"], "rotation": 0, "treasure": null, "bonus": null, "isFixed": false},
              {"entrances": ["UP", "RIGHT"], "rotation": 0, "treasure": null, "bonus": null, "isFixed": true}
            ],
            [
              {"entrances": ["UP", "RIGHT"], "rotation": 0, "treasure": null, "bonus": null, "isFixed": false},
              {"entrances": ["UP", "RIGHT"], "rotation": 0, "treasure": null, "bonus": null, "isFixed": false},
              {"entrances": ["UP", "RIGHT"], "rotation": 0, "treasure": null, "bonus": null, "isFixed": false}
            ],
            [
              {"entrances": ["UP", "RIGHT"], "rotation": 0, "treasure": null, "bonus": null, "isFixed": true},
              {"entrances": ["UP", "RIGHT"], "rotation": 0, "treasure": null, "bonus": null, "isFixed": false},
              {"entrances": ["UP", "RIGHT"], "rotation": 0, "treasure": null, "bonus": null, "isFixed": true}
            ]
          ],
          "spareTile": {"entrances": ["UP", "RIGHT"], "rotation": 0, "treasure": null, "bonus": "SWAP", "isFixed": false},
          "lastPush": {"rowIndex": 1, "columnIndex": 0, "rotation": 1, "direction": "RIGHT"}
        }
        """;

        Board expected = new Board(
            3,
            3,
            List.of(
                List.of(fixedTile(), looseTile(), fixedTile()),
                List.of(looseTile(), looseTile(), looseTile()),
                List.of(fixedTile(), looseTile(), fixedTile())
            ),
            new Tile(List.of(Direction.UP, Direction.RIGHT), 0, null, BonusType.SWAP, false),
            new Push(1, 0, 1, Direction.RIGHT)
        );

        // Verify JSON to Java.
        assertEquals(expected, mapper.readValue(json, Board.class));

        // Verify Java to JSON.
        assertEquals(
            mapper.readTree(json),
            mapper.readTree(mapper.writeValueAsString(expected))
        );
    }

    @Test
    @Tag("M-09")
    void keepsIsPrefixOfBooleanFields() throws Exception {
        List<Message> messages = List.of(
            new ConnectAckMessage(
                new ConnectAckMessage.Data("p-101", "Alice", PlayerColor.RED, true, "token")
            ),
            new LobbyStateMessage(
                new LobbyStateMessage.Data(
                    List.of(new LobbyPlayer("p-101", "Alice", PlayerColor.RED, true, true, true)),
                    true
                )
            ),
            exampleGameState(TurnState.WAITING_FOR_PUSH, null, 1, false),
            new PlayerUpdatedMessage(
                new PlayerUpdatedMessage.Data("p-101", true, true)
            ),
            new RematchStatusMessage(
                new RematchStatusMessage.Data(List.of(), 0, true)
            )
        );

        Set<String> names = new TreeSet<>();
        for (Message message : messages) {
            collectFieldNames(mapper.readTree(codec.encode(message)), names);
        }

        assertTrue(names.containsAll(Set.of(
            "isAdmin",
            "isAiControlled",
            "isConnected",
            "isFixed",
            "isOpenForNewPlayers"
        )), names.toString());

        for (String stripped : List.of(
            "admin",
            "aiControlled",
            "connected",
            "fixed",
            "openForNewPlayers"
        )) {
            assertFalse(names.contains(stripped), stripped);
        }
    }

    @Test
    @Tag("M-09")
    void writesBonusTypeOnceInBonusUsed() throws Exception {
        List<BonusUsedMessage> messages = List.of(
            new BonusUsedMessage(new BonusUsedMessage.BeamData(
                "p-101", new BonusUsedMessage.BeamDetails(new Coordinates(5, 2))
            )),
            new BonusUsedMessage(new BonusUsedMessage.SwapData(
                "p-101", new BonusUsedMessage.SwapDetails("p-102")
            )),
            new BonusUsedMessage(new BonusUsedMessage.PushFixedData(
                "p-101", new Push(0, 2, 2, Direction.DOWN)
            )),
            new BonusUsedMessage(new BonusUsedMessage.PushTwiceData(
                "p-101", new BonusUsedMessage.PushTwiceDetails(List.of(
                    new Push(1, 0, 1, Direction.RIGHT),
                    new Push(0, 3, 0, Direction.DOWN)
                ))
            ))
        );

        List<String> bonusTypes = new ArrayList<>();
        for (BonusUsedMessage message : messages) {
            String json = codec.encode(message);

            assertEquals(1, json.split("\"bonusType\"", -1).length - 1, json);
            bonusTypes.add(mapper.readTree(json).get("data").get("bonusType").asText());
        }

        assertEquals(List.of("BEAM", "SWAP", "PUSH_FIXED", "PUSH_TWICE"), bonusTypes);
    }

    @Test
    @Tag("M-09")
    void preservesTimestampTextDuringRoundTrip() throws Exception {
        // Not an AsyncAPI example: a valid UtcTimestamp with fractional seconds.
        String json = """
        {
          "type": "SERVER_INFO",
          "data": {
            "serverVersion": "2.0.0",
            "serverTime": "2026-09-15T18:00:00.000Z",
            "motd": ""
          }
        }
        """;

        ServerInfoMessage message = assertInstanceOf(
            ServerInfoMessage.class,
            codec.decode(json)
        );

        assertEquals("2026-09-15T18:00:00.000Z", message.data().serverTime());
        assertEquals(
            "2026-09-15T18:00:00.000Z",
            mapper.readTree(codec.encode(message)).get("data").get("serverTime").asText()
        );
    }

    @Test
    @Tag("A-46")
    void ignoresUnknownEventFields() throws Exception {
        String json = """
        {
          "type": "TIMEOUT_WARNING",
          "data": {
            "playerId": "p-102",
            "countdownSeconds": 3,
            "serverExtension": {"reason": "idle"}
          }
        }
        """;

        assertEquals(
            new TimeoutWarningMessage(new TimeoutWarningMessage.Data("p-102", 3)),
            codec.decode(json)
        );
    }

    @ParameterizedTest
    @Tag("M-09")
    @ValueSource(strings = {
        // Missing or null required fields.
        """
        {"type":"SERVER_INFO","data":{"serverVersion":"2.0.0","motd":""}}
        """,
        """
        {"type":"CONNECT_ACK","data":{"playerId":"p-101","username":"Alice","playerColor":"RED","isAdmin":null,"identifierToken":"t"}}
        """,
        """
        {"type":"LOBBY_STATE","data":{"players":[null],"canStart":true}}
        """,
        """
        {"type":"GAME_STATE_UPDATE","data":{"board":null,"players":[],"currentTurnInfo":null}}
        """,
        """
        {"type":"TREASURE_FOUND","data":{"playerId":"p-101","pointsAwarded":20}}
        """,
        """
        {"type":"PLAYER_UPDATED","data":{"isConnected":false}}
        """,
        """
        {"type":"ERROR","data":{"errorCode":"NOT_YOUR_TURN"}}
        """,

        // GAME_OVER.winnerPlayerId is required and must not be null.
        """
        {"type":"GAME_OVER","data":{"reason":"HOME_REACHED_ALL_TREASURES","ranking":[]}}
        """,
        """
        {"type":"GAME_OVER","data":{"reason":"HOME_REACHED_ALL_TREASURES","winnerPlayerId":null,"ranking":[]}}
        """,

        // Missing, null or unknown reasons; the values are case-sensitive.
        """
        {"type":"GAME_OVER","data":{"winnerPlayerId":"p-101","ranking":[]}}
        """,
        """
        {"type":"GAME_OVER","data":{"reason":null,"winnerPlayerId":"p-101","ranking":[]}}
        """,
        """
        {"type":"GAME_OVER","data":{"reason":"ADMIN_ABORT","winnerPlayerId":"p-101","ranking":[]}}
        """,
        """
        {"type":"PLAYER_DISCONNECTED","data":{"playerId":"p-102"}}
        """,
        """
        {"type":"PLAYER_DISCONNECTED","data":{"playerId":"p-102","reason":null}}
        """,
        """
        {"type":"PLAYER_DISCONNECTED","data":{"playerId":"p-102","reason":"KICKED"}}
        """,
        """
        {"type":"PLAYER_DISCONNECTED","data":{"playerId":"p-102","reason":"left"}}
        """,

        // Missing, unknown or mismatching bonus type and missing details.
        """
        {"type":"BONUS_USED","data":{"playerId":"p-101","details":{"turnState":"WAITING_FOR_PUSH"}}}
        """,
        """
        {"type":"BONUS_USED","data":{"playerId":"p-101","bonusType":"FLY","details":{}}}
        """,
        """
        {"type":"BONUS_USED","data":{"playerId":"p-101","bonusType":"SWAP","details":{"targetCoordinates":{"row":5,"column":2}}}}
        """,
        """
        {"type":"BONUS_USED","data":{"playerId":"p-101","bonusType":"BEAM"}}
        """,
        """
        {"type":"BONUS_USED","data":{"playerId":"p-101","bonusType":"PUSH_TWICE","details":null}}
        """,

        // PUSH_TWICE needs exactly two pushes; the turn phase of 2.0.0 is not enough.
        """
        {"type":"BONUS_USED","data":{"playerId":"p-101","bonusType":"PUSH_TWICE","details":{"turnState":"WAITING_FOR_PUSH"}}}
        """,
        """
        {"type":"BONUS_USED","data":{"playerId":"p-101","bonusType":"PUSH_TWICE","details":{"pushes":null}}}
        """,
        """
        {"type":"BONUS_USED","data":{"playerId":"p-101","bonusType":"PUSH_TWICE","details":{"pushes":[{"rowIndex":1,"columnIndex":0,"rotation":1,"direction":"RIGHT"}]}}}
        """,
        """
        {"type":"BONUS_USED","data":{"playerId":"p-101","bonusType":"PUSH_TWICE","details":{"pushes":[{"rowIndex":1,"columnIndex":0,"rotation":1,"direction":"RIGHT"},null]}}}
        """,
        """
        {"type":"BONUS_USED","data":{"playerId":"p-101","bonusType":"PUSH_TWICE","details":{"pushes":[{"rowIndex":1,"columnIndex":0,"rotation":1,"direction":"RIGHT"},{"rowIndex":1,"columnIndex":0,"rotation":1,"direction":"RIGHT"},{"rowIndex":1,"columnIndex":0,"rotation":1,"direction":"RIGHT"}]}}}
        """,

        // Unknown error code.
        """
        {"type":"ERROR","data":{"errorCode":"FLY","correlationType":"PUSH_TILE"}}
        """
    })
    void rejectsMissingOrNullEventFields(String json) {
        assertThrows(
            InvalidMessageException.class,
            () -> codec.decode(json)
        );
    }

    private <T extends Message> void assertRoundTrip(
        String json,
        Class<T> type,
        T expected
    ) throws Exception {
        // Verify JSON to Java, including the mapping of type to its class.
        T decoded = assertInstanceOf(type, codec.decode(json));
        assertEquals(expected, decoded);

        // Verify Java to JSON, independently of formatting and field order.
        assertEquals(
            mapper.readTree(json),
            mapper.readTree(codec.encode(decoded))
        );
    }

    // Game state of the GAME_STATE_UPDATE examples, which differ only in the turn info
    // and in whether Bob has left the game.
    private static GameStateUpdateMessage exampleGameState(
        TurnState turnState,
        BonusType activeBonus,
        int remainingPushes,
        boolean bobHasLeft
    ) {
        Tile treasureTile = new Tile(
            List.of(Direction.UP, Direction.RIGHT),
            0,
            new Treasure(4),
            null,
            false
        );

        Board board = new Board(
            3,
            3,
            List.of(
                List.of(fixedTile(), looseTile(), fixedTile()),
                List.of(looseTile(), treasureTile, looseTile()),
                List.of(fixedTile(), looseTile(), fixedTile())
            ),
            looseTile(),
            null
        );

        List<GamePlayer> players = List.of(
            new GamePlayer(
                "p-101",
                "Alice",
                PlayerColor.RED,
                new Coordinates(0, 0),
                new Coordinates(0, 0),
                6,
                List.of(),
                true,
                false,
                false
            ),
            new GamePlayer(
                "p-102",
                "Bob",
                PlayerColor.BLUE,
                bobHasLeft ? null : new Coordinates(2, 2),
                new Coordinates(2, 2),
                6,
                List.of(),
                !bobHasLeft,
                bobHasLeft,
                false
            )
        );

        CurrentTurnInfo turnInfo = new CurrentTurnInfo(
            "p-101",
            turnState,
            "2026-09-15T18:02:30Z",
            List.of(),
            activeBonus,
            remainingPushes
        );

        return new GameStateUpdateMessage(
            new GameStateUpdateMessage.Data(board, players, turnInfo)
        );
    }

    @ParameterizedTest
    @Tag("M-09")
    @ValueSource(strings = {
        // Missing fields.
        "\"hasLeft\":false,\"scoreBreakdown\":{\"treasurePoints\":1,\"achievementPoints\":0}",
        "\"isConnected\":true,\"scoreBreakdown\":{\"treasurePoints\":1,\"achievementPoints\":0}",
        "\"isConnected\":true,\"hasLeft\":false",
        "\"isConnected\":true,\"hasLeft\":false,\"scoreBreakdown\":{\"achievementPoints\":0}",
        "\"isConnected\":true,\"hasLeft\":false,\"scoreBreakdown\":{\"treasurePoints\":1}",

        // Null instead of a value.
        "\"isConnected\":true,\"hasLeft\":false,\"scoreBreakdown\":null"
    })
    void rejectsIncompleteRankingEntry(String fields) {
        assertThrows(
            InvalidMessageException.class,
            () -> codec.decode(gameOverWithRankingFields(fields))
        );
    }

    @Test
    @Tag("F-314")
    void ignoresFurtherKindsOfPoints() throws Exception {
        String json = gameOverWithRankingFields(
            "\"isConnected\":true,\"hasLeft\":false,\"scoreBreakdown\":"
                + "{\"treasurePoints\":1,\"achievementPoints\":2,\"winnerBonusPoints\":3}"
        );

        GameOverMessage message = assertInstanceOf(GameOverMessage.class, codec.decode(json));

        assertEquals(
            new ScoreBreakdown(1, 2),
            message.data().ranking().get(0).scoreBreakdown()
        );
    }

    private static String gameOverWithRankingFields(String fields) {
        return """
        {"type":"GAME_OVER","data":{"reason":"TIME_UP","winnerPlayerId":"p-101","ranking":[
        {"rank":1,"playerId":"p-101","username":"Alice","totalScore":6,
        "stats":{"stepsTaken":0,"tilesPushed":0,"treasuresCollected":0,"blockedPaths":0,"achievements":[]},
        %s}]}}
        """.formatted(fields);
    }

    @Test
    @Tag("M-09")
    void writesExplicitNullForPositionOfPlayerWhoHasLeft() throws Exception {
        String json = codec.encode(
            exampleGameState(TurnState.WAITING_FOR_PUSH, null, 1, true)
        );

        JsonNode bob = mapper.readTree(json).get("data").get("players").get(1);

        assertTrue(bob.has("currentPosition"));
        assertTrue(bob.get("currentPosition").isNull());
    }

    @ParameterizedTest
    @Tag("M-09")
    @ValueSource(strings = {
        // Missing or null fields.
        "\"isConnected\":true,\"hasLeft\":false",
        "\"currentPosition\":{\"row\":2,\"column\":2},\"isConnected\":true",
        "\"currentPosition\":{\"row\":2,\"column\":2},\"isConnected\":true,\"hasLeft\":null",

        // A player who has left has no figure and is not connected.
        "\"currentPosition\":{\"row\":2,\"column\":2},\"isConnected\":false,\"hasLeft\":true",
        "\"currentPosition\":null,\"isConnected\":true,\"hasLeft\":true",

        // A player who is still in the game has a figure.
        "\"currentPosition\":null,\"isConnected\":false,\"hasLeft\":false"
    })
    void rejectsContradictoryGamePlayer(String fields) {
        String json = """
        {"playerId":"p-102","username":"Bob","playerColor":"BLUE",
        "homePosition":{"row":2,"column":2},"remainingTreasureCount":6,
        "availableBonuses":[],"isAiControlled":false,%s}
        """.formatted(fields);

        assertThrows(
            JsonProcessingException.class,
            () -> mapper.readerFor(GamePlayer.class)
                .with(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .readValue(json)
        );
    }

    @Test
    @Tag("M-09")
    void writesExplicitNullWithoutActiveBonus() throws Exception {
        String json = codec.encode(
            exampleGameState(TurnState.WAITING_FOR_BONUS_USE, null, 1, false)
        );

        JsonNode turnInfo = mapper.readTree(json).get("data").get("currentTurnInfo");

        assertTrue(turnInfo.has("activeBonus"));
        assertTrue(turnInfo.get("activeBonus").isNull());
    }

    @ParameterizedTest
    @Tag("M-09")
    @ValueSource(strings = {
        // Missing activeBonus or remainingPushes.
        "\"remainingPushes\":1",
        "\"activeBonus\":null",

        // Unknown bonus and invalid numbers.
        "\"activeBonus\":\"FLY\",\"remainingPushes\":1",
        "\"activeBonus\":null,\"remainingPushes\":null",
        "\"activeBonus\":null,\"remainingPushes\":1.5"
    })
    void rejectsInvalidBonusFieldsInTurnInfo(String fields) throws Exception {
        String valid = codec.encode(
            exampleGameState(TurnState.WAITING_FOR_BONUS_USE, null, 1, false)
        );
        String validFields = "\"activeBonus\":null,\"remainingPushes\":1";
        assertTrue(valid.contains(validFields));

        assertThrows(
            InvalidMessageException.class,
            () -> codec.decode(valid.replace(validFields, fields))
        );
    }

    private static Tile fixedTile() {
        return new Tile(List.of(Direction.UP, Direction.RIGHT), 0, null, null, true);
    }

    private static Tile looseTile() {
        return new Tile(List.of(Direction.UP, Direction.RIGHT), 0, null, null, false);
    }

    private static Set<String> fieldNamesOf(JsonNode node) {
        return node.properties().stream()
            .map(Map.Entry::getKey)
            .collect(Collectors.toCollection(TreeSet::new));
    }

    // Collects the field names of all objects in the tree, including nested ones.
    private static void collectFieldNames(JsonNode node, Set<String> names) {
        if (node.isObject()) {
            for (Map.Entry<String, JsonNode> field : node.properties()) {
                names.add(field.getKey());
                collectFieldNames(field.getValue(), names);
            }
        } else if (node.isArray()) {
            for (JsonNode element : node) {
                collectFieldNames(element, names);
            }
        }
    }
}

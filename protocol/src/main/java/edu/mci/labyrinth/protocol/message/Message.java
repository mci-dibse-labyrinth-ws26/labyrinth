package edu.mci.labyrinth.protocol.message;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.command.MoveFigureMessage;
import edu.mci.labyrinth.protocol.message.command.PassMoveMessage;
import edu.mci.labyrinth.protocol.message.command.PushTileMessage;
import edu.mci.labyrinth.protocol.message.command.RematchRequestMessage;
import edu.mci.labyrinth.protocol.message.command.SetAiModeMessage;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;
import edu.mci.labyrinth.protocol.message.command.UpdateLobbySettingsMessage;
import edu.mci.labyrinth.protocol.message.command.UseBonusMessage;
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

/**
 * A WebSocket message identified by its JSON type field.
 * Client commands live in {@code message.command}, server events in {@code message.event}.
 */
@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "type"
)
@JsonSubTypes({
    // Client commands.
    @JsonSubTypes.Type(value = ConnectMessage.class, name = "CONNECT"),
    @JsonSubTypes.Type(value = DisconnectMessage.class, name = "DISCONNECT"),
    @JsonSubTypes.Type(value = UpdateLobbySettingsMessage.class, name = "UPDATE_LOBBY_SETTINGS"),
    @JsonSubTypes.Type(value = StartGameMessage.class, name = "START_GAME"),
    @JsonSubTypes.Type(value = PushTileMessage.class, name = "PUSH_TILE"),
    @JsonSubTypes.Type(value = MoveFigureMessage.class, name = "MOVE_FIGURE"),
    @JsonSubTypes.Type(value = PassMoveMessage.class, name = "PASS_MOVE"),
    @JsonSubTypes.Type(value = UseBonusMessage.class, name = "USE_BONUS"),
    @JsonSubTypes.Type(value = SetAiModeMessage.class, name = "SET_AI_MODE"),
    @JsonSubTypes.Type(value = RematchRequestMessage.class, name = "REMATCH_REQUEST"),

    // Server events, in the order of the protocol standard.
    @JsonSubTypes.Type(value = ServerInfoMessage.class, name = "SERVER_INFO"),
    @JsonSubTypes.Type(value = ConnectAckMessage.class, name = "CONNECT_ACK"),
    @JsonSubTypes.Type(value = LobbySettingsMessage.class, name = "LOBBY_SETTINGS"),
    @JsonSubTypes.Type(value = LobbyStateMessage.class, name = "LOBBY_STATE"),
    @JsonSubTypes.Type(value = GameStartedMessage.class, name = "GAME_STARTED"),
    @JsonSubTypes.Type(value = NextTreasureMessage.class, name = "NEXT_TREASURE"),
    @JsonSubTypes.Type(value = GameStateUpdateMessage.class, name = "GAME_STATE_UPDATE"),
    @JsonSubTypes.Type(value = BonusSpawnedMessage.class, name = "BONUS_SPAWNED"),
    @JsonSubTypes.Type(value = BonusCollectedMessage.class, name = "BONUS_COLLECTED"),
    @JsonSubTypes.Type(value = BonusUsedMessage.class, name = "BONUS_USED"),
    @JsonSubTypes.Type(value = AchievementCatalogMessage.class, name = "ACHIEVEMENT_CATALOG"),
    @JsonSubTypes.Type(value = TreasureFoundMessage.class, name = "TREASURE_FOUND"),
    @JsonSubTypes.Type(value = PlayerUpdatedMessage.class, name = "PLAYER_UPDATED"),
    @JsonSubTypes.Type(value = AchievementUnlockedMessage.class, name = "ACHIEVEMENT_UNLOCKED"),
    @JsonSubTypes.Type(value = TimeoutWarningMessage.class, name = "TIMEOUT_WARNING"),
    @JsonSubTypes.Type(value = PlayerDisconnectedMessage.class, name = "PLAYER_DISCONNECTED"),
    @JsonSubTypes.Type(value = GameOverMessage.class, name = "GAME_OVER"),
    @JsonSubTypes.Type(value = RematchStatusMessage.class, name = "REMATCH_STATUS"),
    @JsonSubTypes.Type(value = ErrorMessage.class, name = "ERROR")
})
public interface Message {
}

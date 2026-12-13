package edu.mci.labyrinth.server.ui;

import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.server.log.GameLogEntry;
import java.util.Objects;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.value.ObservableValue;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableColumn.CellDataFeatures;
import javafx.scene.control.TableView;
import javafx.util.Callback;

/**
 * Connects the controls of {@code ServerView.fxml} with the lobby and the game log
 * (M-01, M-07, F-205, F-206).
 */
public final class ServerController {

    private static final String WARN_STYLE = "log-warn";
    private static final String ERROR_STYLE = "log-error";

    private final LobbyViewModel lobby;
    private final GameLogViewModel gameLog;
    private final String summaryText;

    @FXML
    private Label summary;
    @FXML
    private TableView<LobbyRow> players;
    @FXML
    private TableColumn<LobbyRow, String> nameColumn;
    @FXML
    private TableColumn<LobbyRow, PlayerColor> colorColumn;
    @FXML
    private TableColumn<LobbyRow, String> adminColumn;
    @FXML
    private TableColumn<LobbyRow, String> aiColumn;
    @FXML
    private TableColumn<LobbyRow, String> connectedColumn;
    @FXML
    private Label status;
    @FXML
    private Button startButton;
    @FXML
    private ListView<GameLogEntry> log;

    /**
     * Creates the controller.
     *
     * @param lobby state of the lobby view
     * @param gameLog lines of the game log
     * @param summaryText line at the top of the window, for example name and port
     */
    public ServerController(LobbyViewModel lobby, GameLogViewModel gameLog, String summaryText) {
        this.lobby = Objects.requireNonNull(lobby, "Lobby view model must not be null");
        this.gameLog = Objects.requireNonNull(gameLog, "Log view model must not be null");
        this.summaryText = Objects.requireNonNull(summaryText, "Summary must not be null");
    }

    @FXML
    private void initialize() {
        summary.setText(summaryText);

        nameColumn.setCellValueFactory(
                cell -> new ReadOnlyStringWrapper(cell.getValue().username()));
        colorColumn.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(cell.getValue().color()));
        adminColumn.setCellValueFactory(yesNo(LobbyRow::admin));
        aiColumn.setCellValueFactory(yesNo(LobbyRow::aiControlled));
        connectedColumn.setCellValueFactory(yesNo(LobbyRow::connected));
        players.setItems(lobby.players());
        status.textProperty().bind(lobby.statusProperty());
        startButton.disableProperty().bind(lobby.canStartProperty().not());

        log.setItems(gameLog.entries());
        log.setCellFactory(view -> new LogCell());
        gameLog.entries().addListener((ListChangeListener<GameLogEntry>) change ->
                log.scrollTo(gameLog.entries().size() - 1));
    }

    @FXML
    private void onStartGame() {
        lobby.startGame();
    }

    private static Callback<CellDataFeatures<LobbyRow, String>, ObservableValue<String>> yesNo(
            Function<LobbyRow, Boolean> flag) {
        return cell -> new ReadOnlyStringWrapper(flag.apply(cell.getValue()) ? "ja" : "nein");
    }

    /** Shows a log line and colors warnings and errors. */
    private static final class LogCell extends ListCell<GameLogEntry> {

        @Override
        protected void updateItem(GameLogEntry entry, boolean empty) {
            super.updateItem(entry, empty);
            getStyleClass().removeAll(WARN_STYLE, ERROR_STYLE);
            if (empty || entry == null) {
                setText(null);
                return;
            }
            setText(entry.format());
            if ("WARN".equals(entry.level())) {
                getStyleClass().add(WARN_STYLE);
            } else if ("ERROR".equals(entry.level())) {
                getStyleClass().add(ERROR_STYLE);
            }
        }
    }
}

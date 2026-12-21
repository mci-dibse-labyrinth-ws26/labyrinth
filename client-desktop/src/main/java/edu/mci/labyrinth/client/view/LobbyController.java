package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.viewmodel.LobbyViewModel;
import edu.mci.labyrinth.core.GameConfig;
import java.util.ArrayList;
import java.util.List;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory.IntegerSpinnerValueFactory;
import javafx.scene.layout.VBox;

/**
 * Binds the lobby view to its view model (F-304).
 */
final class LobbyController {

    private final LobbyViewModel viewModel;

    /** Keeps the object views of the integer properties alive for the bidirectional bindings. */
    private final List<ObjectProperty<Integer>> spinnerBindings = new ArrayList<>();

    @FXML
    private ListView<PlayerInfo> playerList;
    @FXML
    private Label waitingLabel;
    @FXML
    private VBox configCard;
    @FXML
    private Spinner<Integer> rowsSpinner;
    @FXML
    private Spinner<Integer> colsSpinner;
    @FXML
    private Spinner<Integer> maxPlayersSpinner;
    @FXML
    private Spinner<Integer> treasuresSpinner;
    @FXML
    private Spinner<Integer> durationSpinner;
    @FXML
    private Spinner<Integer> bonusSpinner;
    @FXML
    private Label errorLabel;
    @FXML
    private Button startButton;

    LobbyController(LobbyViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @FXML
    private void initialize() {
        playerList.setItems(viewModel.players());
        playerList.setCellFactory(list -> new PlayerCell(this::statusOf));

        waitingLabel.visibleProperty().bind(
                viewModel.adminProperty().not().and(viewModel.connectedProperty()));
        waitingLabel.managedProperty().bind(waitingLabel.visibleProperty());
        configCard.visibleProperty().bind(viewModel.adminProperty());
        configCard.managedProperty().bind(configCard.visibleProperty());

        bind(rowsSpinner, viewModel.rowsProperty(),
                GameConfig.MIN_BOARD_SIZE, GameConfig.MAX_BOARD_SIZE, 2);
        bind(colsSpinner, viewModel.colsProperty(),
                GameConfig.MIN_BOARD_SIZE, GameConfig.MAX_BOARD_SIZE, 2);
        bind(maxPlayersSpinner, viewModel.maxPlayersProperty(),
                GameConfig.MIN_PLAYERS, GameConfig.MAX_PLAYERS, 1);
        bind(treasuresSpinner, viewModel.treasuresPerPlayerProperty(),
                1, GameConfig.MAX_TREASURES, 1);
        bind(durationSpinner, viewModel.gameDurationMinutesProperty(), 0, 120, 5);
        bind(bonusSpinner, viewModel.bonusSpawnIntervalProperty(), 0, 10, 1);
        bonusSpinner.setDisable(true);

        errorLabel.textProperty().bind(viewModel.errorMessageProperty());
        errorLabel.visibleProperty().bind(viewModel.errorMessageProperty().isNotEmpty());
        errorLabel.managedProperty().bind(errorLabel.visibleProperty());
        startButton.disableProperty().bind(viewModel.canStartProperty().not());
    }

    private void bind(Spinner<Integer> spinner, IntegerProperty property, int min, int max,
            int step) {
        IntegerSpinnerValueFactory factory =
                new IntegerSpinnerValueFactory(min, max, property.get(), step);
        spinner.setValueFactory(factory);
        ObjectProperty<Integer> value = property.asObject();
        spinnerBindings.add(value);
        factory.valueProperty().bindBidirectional(value);
    }

    private String statusOf(PlayerInfo player) {
        List<String> parts = new ArrayList<>();
        if (player.equals(viewModel.ownPlayerProperty().get())) {
            parts.add("du");
        }
        if (player.admin()) {
            parts.add("Admin");
        }
        if (player.aiControlled()) {
            parts.add("KI");
        }
        parts.add(player.connected() ? "verbunden" : "getrennt");
        return String.join(" · ", parts);
    }

    @FXML
    private void startGame() {
        viewModel.startGame();
    }

    @FXML
    private void leave() {
        viewModel.leave();
    }
}

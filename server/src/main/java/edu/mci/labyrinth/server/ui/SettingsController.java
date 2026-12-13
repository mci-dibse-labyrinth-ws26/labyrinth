package edu.mci.labyrinth.server.ui;

import edu.mci.labyrinth.server.config.ServerSettings;
import edu.mci.labyrinth.server.config.SettingKey;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;

/**
 * Connects the controls of {@code SettingsView.fxml} with the {@link SettingsViewModel}
 * (F-201, F-202).
 *
 * <p>The controller only binds controls and forwards button clicks; all checks are in the view
 * model.
 */
public final class SettingsController {

    private final SettingsViewModel viewModel;
    private final Consumer<ServerSettings> onAccepted;

    @FXML
    private TextField serverName;
    @FXML
    private TextField port;
    @FXML
    private TextField directoryUrl;
    @FXML
    private TextField rows;
    @FXML
    private TextField cols;
    @FXML
    private TextField maxPlayers;
    @FXML
    private TextField treasuresPerPlayer;
    @FXML
    private TextField gameDuration;
    @FXML
    private Label turnTimeout;
    @FXML
    private TextField bonusInterval;
    @FXML
    private TextField maxBonuses;
    @FXML
    private CheckBox autostart;
    @FXML
    private TextField lobbyCountdown;
    @FXML
    private TextField seed;
    @FXML
    private Label inventorySize;
    @FXML
    private ListView<String> errors;

    /**
     * Creates the controller.
     *
     * @param viewModel state of the form
     * @param onAccepted called with the settings once all values are valid
     */
    public SettingsController(SettingsViewModel viewModel, Consumer<ServerSettings> onAccepted) {
        this.viewModel = Objects.requireNonNull(viewModel, "View model must not be null");
        this.onAccepted = Objects.requireNonNull(onAccepted, "Callback must not be null");
    }

    @FXML
    private void initialize() {
        Map<SettingKey, TextField> fields = Map.ofEntries(
                Map.entry(SettingKey.SERVER_NAME, serverName),
                Map.entry(SettingKey.PORT, port),
                Map.entry(SettingKey.DIRECTORY_URL, directoryUrl),
                Map.entry(SettingKey.ROWS, rows),
                Map.entry(SettingKey.COLS, cols),
                Map.entry(SettingKey.MAX_PLAYERS, maxPlayers),
                Map.entry(SettingKey.TREASURES_PER_PLAYER, treasuresPerPlayer),
                Map.entry(SettingKey.GAME_DURATION_SECONDS, gameDuration),
                Map.entry(SettingKey.BONUS_SPAWN_INTERVAL, bonusInterval),
                Map.entry(SettingKey.MAX_BONUSES, maxBonuses),
                Map.entry(SettingKey.LOBBY_COUNTDOWN_SECONDS, lobbyCountdown),
                Map.entry(SettingKey.SEED, seed));
        fields.forEach((key, field) -> field.textProperty()
                .bindBidirectional(viewModel.text(key)));
        autostart.selectedProperty().bindBidirectional(viewModel.autostartProperty());
        turnTimeout.setText(ServerSettings.TURN_TIMEOUT_SECONDS + " s (fest vorgegeben)");
        inventorySize.setText(ServerSettings.INVENTORY_SIZE + " (fest vorgegeben)");
        seed.setPromptText("leer = zufällig");

        errors.setItems(viewModel.errors());
        errors.visibleProperty().bind(Bindings.isNotEmpty(viewModel.errors()));
        errors.managedProperty().bind(errors.visibleProperty());
    }

    @FXML
    private void onDefaults() {
        viewModel.load(ServerSettings.DEFAULTS);
    }

    @FXML
    private void onStart() {
        viewModel.submit().ifPresent(onAccepted);
    }
}

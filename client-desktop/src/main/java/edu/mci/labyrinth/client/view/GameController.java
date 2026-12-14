package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.viewmodel.GameViewModel;
import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.Treasure;
import java.util.ArrayList;
import java.util.List;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.MapChangeListener;
import javafx.fxml.FXML;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/**
 * Binds the game view to its view model (F-305).
 *
 * <p>A timeline refreshes the remaining times once a second until {@link #stop()} is called.
 */
final class GameController {

    private final GameViewModel viewModel;
    private final BoardView boardView = new BoardView();
    private final Timeline clock = new Timeline(
            new KeyFrame(Duration.seconds(1), event -> refreshTimes()));

    @FXML
    private StackPane boardContainer;
    @FXML
    private Label targetBadge;
    @FXML
    private Label targetName;
    @FXML
    private Canvas spareCanvas;
    @FXML
    private Label turnTimeLabel;
    @FXML
    private Label gameTimeLabel;
    @FXML
    private ListView<PlayerInfo> playerList;
    @FXML
    private ListView<String> eventList;

    GameController(GameViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @FXML
    private void initialize() {
        boardView.boardProperty().bind(viewModel.boardProperty());
        boardView.setFigures(viewModel.figurePositions());
        boardView.setHomes(viewModel.homePositions());
        boardView.setInsertionPoints(viewModel.insertionPoints());
        boardView.setHighlighted(viewModel.reachablePositions());
        boardView.selectedPushProperty().bind(viewModel.selectedPushProperty());
        boardView.blockedPushProperty().bind(viewModel.blockedPushProperty());
        boardView.insertionEnabledProperty().bind(viewModel.canRotateProperty());
        boardView.targetProperty().bind(viewModel.ownTargetProperty());
        boardView.setOnInsertionClicked(this::insertionClicked);
        boardView.setOnFieldClicked(viewModel::chooseField);
        boardContainer.getChildren().add(boardView);

        showTarget(viewModel.ownTargetProperty().get());
        viewModel.ownTargetProperty().addListener((obs, old, target) -> showTarget(target));
        targetName.textProperty().bind(viewModel.ownTargetTextProperty());
        drawSpareTile(viewModel.spareTileProperty().get());
        viewModel.spareTileProperty().addListener((obs, old, tile) -> drawSpareTile(tile));

        turnTimeLabel.textProperty().bind(viewModel.turnTimeTextProperty());
        gameTimeLabel.textProperty().bind(viewModel.gameTimeTextProperty());

        playerList.setItems(viewModel.players());
        playerList.setCellFactory(list -> new PlayerCell(this::statusOf));
        // The details of a player change without the list itself changing.
        viewModel.remainingTreasures().addListener(
                (MapChangeListener<Object, Object>) change -> playerList.refresh());
        viewModel.bonusInventory().addListener(
                (MapChangeListener<Object, Object>) change -> playerList.refresh());
        viewModel.currentPlayerProperty().addListener((obs, old, color) -> playerList.refresh());
        eventList.setItems(viewModel.events());

        clock.setCycleCount(Animation.INDEFINITE);
        clock.play();
    }

    /**
     * Stops refreshing the remaining times. Called when the screen is left.
     */
    void stop() {
        clock.stop();
    }

    private void refreshTimes() {
        viewModel.refreshTimes();
    }

    /** A click on the chosen arrow pushes, a click on another one shows its preview. */
    private void insertionClicked(Push push) {
        if (push.equals(viewModel.selectedPushProperty().get())) {
            viewModel.confirmPush();
        } else {
            viewModel.selectInsertion(push);
        }
    }

    private void showTarget(Treasure target) {
        targetBadge.setVisible(target != null);
        targetBadge.setManaged(target != null);
        targetBadge.setText(target == null ? "" : GameSymbols.treasureLabel(target));
    }

    private void drawSpareTile(Tile tile) {
        GraphicsContext g = spareCanvas.getGraphicsContext2D();
        g.clearRect(0, 0, spareCanvas.getWidth(), spareCanvas.getHeight());
        if (tile != null) {
            TilePainter.paintTile(g, tile, 0, 0, spareCanvas.getWidth());
        }
    }

    private String statusOf(PlayerInfo player) {
        List<String> parts = new ArrayList<>();
        if (player.color() == viewModel.ownColorProperty().get()) {
            parts.add("du");
        }
        Integer remaining = viewModel.remainingTreasures().get(player.color());
        parts.add("noch " + (remaining == null ? 0 : remaining) + " Schätze");
        if (player.color() == viewModel.currentPlayerProperty().get()) {
            parts.add("am Zug");
        }
        if (player.aiControlled()) {
            parts.add("KI");
        }
        if (!player.connected()) {
            parts.add("getrennt");
        }
        List<BonusType> bonuses = viewModel.bonusInventory().get(player.color());
        if (bonuses != null && !bonuses.isEmpty()) {
            parts.add("Boni: " + String.join(", ",
                    bonuses.stream().map(GameSymbols::bonusName).toList()));
        }
        return String.join(" · ", parts);
    }

    @FXML
    private void leave() {
        viewModel.leave();
    }
}

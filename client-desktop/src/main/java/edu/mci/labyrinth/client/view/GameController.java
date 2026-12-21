package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.viewmodel.GameViewModel;
import edu.mci.labyrinth.client.viewmodel.RankingRow;
import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.Treasure;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.ListChangeListener;
import javafx.collections.MapChangeListener;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Binds the game view to its view model (F-305, F-306).
 *
 * <p>The spare tile is turned with the buttons beside it or by clicking it. A click on an arrow
 * shows the preview of the push, a second click on the same arrow or "Einschieben" pushes. In
 * the move phase a click on a highlighted field moves the figure. After the game the ranking
 * lies over the board (F-310). A timeline refreshes the remaining times once a second until
 * {@link #stop()} is called.
 */
final class GameController {

    private static final double ICON_SIZE = 18;

    /** Height of one line of the ranking. */
    private static final double RANKING_ROW = 28;

    private final GameViewModel viewModel;
    private final BoardView boardView = new BoardView();
    private final Timeline clock = new Timeline(
            new KeyFrame(Duration.seconds(1), event -> refreshTimes()));

    @FXML
    private StackPane boardContainer;
    @FXML
    private StackPane resultPane;
    @FXML
    private Label resultLabel;
    @FXML
    private TableView<RankingRow> rankingTable;
    @FXML
    private TableColumn<RankingRow, Integer> rankColumn;
    @FXML
    private TableColumn<RankingRow, String> nameColumn;
    @FXML
    private TableColumn<RankingRow, Integer> scoreColumn;
    @FXML
    private TableColumn<RankingRow, Integer> treasuresColumn;
    @FXML
    private TableColumn<RankingRow, Integer> stepsColumn;
    @FXML
    private TableColumn<RankingRow, Integer> pushesColumn;
    @FXML
    private TableColumn<RankingRow, Integer> blockedColumn;
    @FXML
    private TableColumn<RankingRow, String> achievementsColumn;
    @FXML
    private Label targetBadge;
    @FXML
    private Label targetName;
    @FXML
    private Canvas spareCanvas;
    @FXML
    private Button rotateButton;
    @FXML
    private Button rotateBackButton;
    @FXML
    private VBox turnCard;
    @FXML
    private Label statusLabel;
    @FXML
    private Button pushButton;
    @FXML
    private Button passButton;
    @FXML
    private Label errorLabel;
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
        boardContainer.getChildren().add(0, boardView);

        showTarget(viewModel.ownTargetProperty().get());
        viewModel.ownTargetProperty().addListener((obs, old, target) -> showTarget(target));
        targetName.textProperty().bind(viewModel.ownTargetTextProperty());
        drawSpareTile(viewModel.spareTileProperty().get());
        viewModel.spareTileProperty().addListener((obs, old, tile) -> drawSpareTile(tile));
        spareCanvas.setOnMouseClicked(event -> viewModel.rotateSpareTile());
        spareCanvas.cursorProperty().bind(Bindings.when(
                viewModel.canRotateProperty()).then(Cursor.HAND).otherwise(Cursor.DEFAULT));
        rotateButton.setGraphic(rotateIcon(true));
        rotateBackButton.setGraphic(rotateIcon(false));
        rotateButton.disableProperty().bind(viewModel.canRotateProperty().not());
        rotateBackButton.disableProperty().bind(viewModel.canRotateProperty().not());

        statusLabel.textProperty().bind(viewModel.statusTextProperty());
        pushButton.disableProperty().bind(viewModel.canPushProperty().not());
        passButton.disableProperty().bind(viewModel.canPassProperty().not());
        errorLabel.textProperty().bind(viewModel.errorMessageProperty());
        errorLabel.visibleProperty().bind(viewModel.errorMessageProperty().isNotEmpty());
        errorLabel.managedProperty().bind(errorLabel.visibleProperty());
        showOwnTurn(viewModel.phaseProperty().get());
        viewModel.phaseProperty().addListener((obs, old, phase) -> showOwnTurn(phase));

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
        eventList.setCellFactory(list -> new WrappingCell());
        viewModel.events().addListener((ListChangeListener<String>) change ->
                eventList.scrollTo(viewModel.events().size() - 1));

        resultPane.visibleProperty().bind(viewModel.gameOverProperty());
        resultPane.managedProperty().bind(viewModel.gameOverProperty());
        resultLabel.textProperty().bind(viewModel.resultTextProperty());
        rankingTable.setItems(viewModel.ranking());
        rankingTable.setFixedCellSize(RANKING_ROW);
        rankingTable.prefHeightProperty().bind(Bindings.size(viewModel.ranking())
                .multiply(RANKING_ROW).add(RANKING_ROW + 6));
        column(rankColumn, RankingRow::rank);
        column(nameColumn, this::rankedName);
        column(scoreColumn, RankingRow::score);
        column(treasuresColumn, RankingRow::treasures);
        column(stepsColumn, RankingRow::steps);
        column(pushesColumn, RankingRow::tilesPushed);
        column(blockedColumn, RankingRow::blockedPaths);
        column(achievementsColumn, RankingRow::achievements);
        achievementsColumn.setCellFactory(list -> new AchievementsCell());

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

    private void showOwnTurn(GameViewModel.Phase phase) {
        turnCard.getStyleClass().remove("own-turn");
        if (phase == GameViewModel.Phase.PUSH || phase == GameViewModel.Phase.MOVE) {
            turnCard.getStyleClass().add("own-turn");
        }
    }

    private static <T> void column(TableColumn<RankingRow, T> column,
            Function<RankingRow, T> value) {
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(
                value.apply(cell.getValue())));
        column.setSortable(false);
    }

    private String rankedName(RankingRow row) {
        String name = row.name();
        if (row.color() != null) {
            name += " (" + GameViewModel.colorName(row.color()) + ")";
        }
        return row.own() ? name + " · du" : name;
    }

    private static Canvas rotateIcon(boolean clockwise) {
        Canvas icon = new Canvas(ICON_SIZE, ICON_SIZE);
        TilePainter.paintRotateIcon(icon.getGraphicsContext2D(), ICON_SIZE, clockwise);
        return icon;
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
    private void rotate() {
        viewModel.rotateSpareTile();
    }

    @FXML
    private void rotateBack() {
        viewModel.rotateSpareTileBack();
    }

    @FXML
    private void push() {
        viewModel.confirmPush();
    }

    @FXML
    private void pass() {
        viewModel.passMove();
    }

    @FXML
    private void leave() {
        viewModel.leave();
    }

    /** List entry whose text wraps instead of being cut at the width of the list. */
    private static final class WrappingCell extends ListCell<String> {

        WrappingCell() {
            setWrapText(true);
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(String text, boolean empty) {
            super.updateItem(text, empty);
            setText(empty ? null : text);
        }
    }

    /** Cell of the achievements that shows the whole list as tooltip, since it may be long. */
    private static final class AchievementsCell extends TableCell<RankingRow, String> {

        @Override
        protected void updateItem(String text, boolean empty) {
            super.updateItem(text, empty);
            boolean blank = empty || text == null || text.isEmpty();
            setText(blank ? null : text);
            setTooltip(blank ? null : new Tooltip(text));
        }
    }
}

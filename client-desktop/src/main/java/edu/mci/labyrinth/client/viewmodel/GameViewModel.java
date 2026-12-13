package edu.mci.labyrinth.client.viewmodel;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.Treasure;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;

/**
 * View model of the game view: board, spare tile, figures, start corners, remaining treasures,
 * own target, times and events (F-305).
 *
 * <p>For now the state is the starting state from the session; moves and server events follow
 * in later tickets.
 */
public final class GameViewModel {

    /** Time limit of a turn in seconds (Pflichtenheft 6.6). */
    public static final int TURN_TIMEOUT_SECONDS = 30;

    private final Navigator navigator;
    private final ClientSession session;

    private final ReadOnlyObjectWrapper<Board> board = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<Tile> spareTile = new ReadOnlyObjectWrapper<>();
    private final ObservableMap<PlayerColor, Position> figurePositions =
            FXCollections.observableMap(new EnumMap<>(PlayerColor.class));
    private final Map<PlayerColor, Position> homePositions;
    private final ObservableMap<PlayerColor, Integer> remainingTreasures =
            FXCollections.observableMap(new EnumMap<>(PlayerColor.class));
    private final ObservableList<PlayerInfo> players = FXCollections.observableArrayList();
    private final ReadOnlyObjectWrapper<PlayerColor> currentPlayer = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<PlayerColor> ownColor = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<Treasure> ownTarget = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyIntegerWrapper turnSecondsLeft =
            new ReadOnlyIntegerWrapper(TURN_TIMEOUT_SECONDS);
    private final ReadOnlyIntegerWrapper gameSecondsLeft = new ReadOnlyIntegerWrapper();
    private final ReadOnlyStringWrapper turnTimeText = new ReadOnlyStringWrapper();
    private final ReadOnlyStringWrapper gameTimeText = new ReadOnlyStringWrapper();
    private final ObservableList<String> events = FXCollections.observableArrayList();
    private final List<Push> insertionPoints;

    /**
     * Creates the view model from the game stored in the session.
     *
     * @param navigator navigation between the screens
     * @param session shared state with game setup, players, own color and game duration
     * @throws IllegalStateException if the session holds no game
     */
    public GameViewModel(Navigator navigator, ClientSession session) {
        this.navigator = Objects.requireNonNull(navigator, "Navigator");
        this.session = Objects.requireNonNull(session, "Session");
        GameSetup setup = session.gameSetupProperty().get();
        if (setup == null) {
            throw new IllegalStateException("The session holds no game");
        }

        board.set(setup.board());
        spareTile.set(setup.board().spareTile());
        figurePositions.putAll(setup.startPositions());
        homePositions = Map.copyOf(setup.startPositions());
        setup.treasureDecks().forEach((color, deck) -> remainingTreasures.put(color, deck.size()));
        for (PlayerColor color : setup.players()) {
            players.add(session.players().stream()
                    .filter(player -> player.color() == color)
                    .findFirst()
                    .orElse(new PlayerInfo(colorName(color), color, false, false, true)));
        }
        currentPlayer.set(setup.turnOrder().get(0));

        PlayerColor own = session.ownColorProperty().get();
        ownColor.set(own);
        List<Treasure> ownDeck = own == null ? List.of() : setup.treasureDecks().get(own);
        ownTarget.set(ownDeck == null || ownDeck.isEmpty() ? null : ownDeck.get(0));

        gameSecondsLeft.set(session.gameDurationSecondsProperty().get());
        turnTimeText.bind(Bindings.createStringBinding(
                () -> formatSeconds(turnSecondsLeft.get()), turnSecondsLeft));
        gameTimeText.bind(Bindings.createStringBinding(
                () -> gameSecondsLeft.get() == 0
                        ? "unbegrenzt"
                        : formatSeconds(gameSecondsLeft.get()),
                gameSecondsLeft));

        insertionPoints = insertionPoints(setup.board().rows(), setup.board().cols());

        events.add("Spiel gestartet: " + setup.board().rows() + " × " + setup.board().cols()
                + ", " + setup.players().size() + " Spieler.");
        events.add(nameOf(currentPlayer.get()) + " ist am Zug.");
    }

    /**
     * Returns the current board.
     *
     * @return read-only property of the board
     */
    public ReadOnlyObjectProperty<Board> boardProperty() {
        return board.getReadOnlyProperty();
    }

    /**
     * Returns the spare tile outside the board.
     *
     * @return read-only property of the spare tile
     */
    public ReadOnlyObjectProperty<Tile> spareTileProperty() {
        return spareTile.getReadOnlyProperty();
    }

    /**
     * Returns the field of every figure on the board.
     *
     * @return unmodifiable observable map from player color to position
     */
    public ObservableMap<PlayerColor, Position> figurePositions() {
        return FXCollections.unmodifiableObservableMap(figurePositions);
    }

    /**
     * Returns the start corner of every player (A-06).
     *
     * @return unmodifiable map from player color to start corner
     */
    public Map<PlayerColor, Position> homePositions() {
        return homePositions;
    }

    /**
     * Returns how many treasures every player still has to find.
     *
     * @return unmodifiable observable map from player color to number of treasures
     */
    public ObservableMap<PlayerColor, Integer> remainingTreasures() {
        return FXCollections.unmodifiableObservableMap(remainingTreasures);
    }

    /**
     * Returns the players of the game in join order.
     *
     * @return observable list of players
     */
    public ObservableList<PlayerInfo> players() {
        return players;
    }

    /**
     * Returns the player whose turn it is.
     *
     * @return read-only property of the current player's color
     */
    public ReadOnlyObjectProperty<PlayerColor> currentPlayerProperty() {
        return currentPlayer.getReadOnlyProperty();
    }

    /**
     * Returns the color of the own player.
     *
     * @return read-only property of the own color, {@code null} if unknown
     */
    public ReadOnlyObjectProperty<PlayerColor> ownColorProperty() {
        return ownColor.getReadOnlyProperty();
    }

    /**
     * Returns the treasure the own player searches next; other players' targets stay hidden
     * (A-05, NF-06).
     *
     * @return read-only property of the own target, {@code null} if unknown
     */
    public ReadOnlyObjectProperty<Treasure> ownTargetProperty() {
        return ownTarget.getReadOnlyProperty();
    }

    /**
     * Returns the remaining time of the current turn.
     *
     * @return read-only property of the remaining seconds
     */
    public ReadOnlyIntegerProperty turnSecondsLeftProperty() {
        return turnSecondsLeft.getReadOnlyProperty();
    }

    /**
     * Returns the remaining time of the current turn as text.
     *
     * @return read-only property in the form {@code m:ss}
     */
    public ReadOnlyStringProperty turnTimeTextProperty() {
        return turnTimeText.getReadOnlyProperty();
    }

    /**
     * Returns the remaining game time; 0 means unlimited.
     *
     * @return read-only property of the remaining seconds
     */
    public ReadOnlyIntegerProperty gameSecondsLeftProperty() {
        return gameSecondsLeft.getReadOnlyProperty();
    }

    /**
     * Returns the remaining game time as text.
     *
     * @return read-only property in the form {@code m:ss} or {@code unbegrenzt}
     */
    public ReadOnlyStringProperty gameTimeTextProperty() {
        return gameTimeText.getReadOnlyProperty();
    }

    /**
     * Returns the events of the game, oldest first (F-308).
     *
     * @return observable list of German event texts
     */
    public ObservableList<String> events() {
        return events;
    }

    /**
     * Returns where the spare tile can be pushed in, shown as arrows around the board.
     *
     * @return unmodifiable list of pushes
     */
    public List<Push> insertionPoints() {
        return insertionPoints;
    }

    /**
     * Leaves the game and returns to the server selection.
     */
    public void leave() {
        session.gameSetupProperty().set(null);
        navigator.resetTo(Screen.CONNECTION);
    }

    /**
     * Lists every push into a movable row or column, that is every odd index, from both sides.
     *
     * <p>A board with {@code n} rows and {@code m} columns has
     * {@code 2 * (n / 2 + m / 2)} insertion points (Pflichtenheft 6, figure 3).
     *
     * @param rows number of rows of the board
     * @param cols number of columns of the board
     * @return pushes ordered by rows first, then columns
     */
    public static List<Push> insertionPoints(int rows, int cols) {
        List<Push> pushes = new ArrayList<>();
        for (int row = 1; row < rows; row += 2) {
            pushes.add(new Push(row, Direction.RIGHT));
            pushes.add(new Push(row, Direction.LEFT));
        }
        for (int col = 1; col < cols; col += 2) {
            pushes.add(new Push(col, Direction.DOWN));
            pushes.add(new Push(col, Direction.UP));
        }
        return List.copyOf(pushes);
    }

    /**
     * Formats a number of seconds as minutes and seconds.
     *
     * @param seconds number of seconds, not negative
     * @return text in the form {@code m:ss}
     */
    public static String formatSeconds(int seconds) {
        if (seconds < 0) {
            throw new IllegalArgumentException("Seconds must not be negative");
        }
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    /**
     * Returns the German name of a player color.
     *
     * @param color the player color
     * @return the color name, for example {@code Rot}
     */
    public static String colorName(PlayerColor color) {
        return switch (color) {
            case RED -> "Rot";
            case BLUE -> "Blau";
            case GREEN -> "Grün";
            case YELLOW -> "Gelb";
        };
    }

    private String nameOf(PlayerColor color) {
        return players.stream()
                .filter(player -> player.color() == color)
                .map(PlayerInfo::name)
                .findFirst()
                .orElse(colorName(color));
    }
}

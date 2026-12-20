package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.Treasure;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.MapChangeListener;
import javafx.collections.ObservableMap;
import javafx.collections.ObservableSet;
import javafx.collections.SetChangeListener;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;

/**
 * Draws a board of any allowed size with a ring of insertion arrows around it (F-305) and takes
 * the clicks and keys of the move input (F-306).
 *
 * <p>The tile size follows the available space, so a 15 x 15 board stays readable at
 * 1280 x 720 pixels (Pflichtenheft 3.3). Arrows show whether they can be chosen, which one is
 * chosen and which one is blocked by the last push; besides the color, the blocked arrow is
 * crossed out and the chosen one is framed, so the states differ without color vision too
 * (NF-07). Reachable fields are highlighted (M-10).
 *
 * <p>Everything that can be clicked can also be chosen with the keyboard (NF-07): once the board
 * has the focus, the arrow keys show a frame and move it over the fields and the arrows, and
 * Enter or Space acts like a click on the framed cell. While the frame is shown these keys are
 * consumed, so they neither fire the default button of the screen nor move the focus away;
 * after a mouse click the frame hides again and Enter keeps confirming the push.
 */
final class BoardView extends Region {

    /** Fraction of a tile used for the radius of a figure. */
    private static final double FIGURE_RADIUS = 0.15;

    /** Distance of a figure from the tile center, as fraction of a tile. */
    private static final double FIGURE_OFFSET = 0.25;

    private final Canvas canvas = new Canvas();
    private final ObjectProperty<Board> board = new SimpleObjectProperty<>();
    private final ObjectProperty<Push> selectedPush = new SimpleObjectProperty<>();
    private final ObjectProperty<Push> blockedPush = new SimpleObjectProperty<>();
    private final ObjectProperty<Treasure> target = new SimpleObjectProperty<>();
    private final BooleanProperty insertionEnabled = new SimpleBooleanProperty();
    private ObservableMap<PlayerColor, Position> figures;
    private ObservableMap<PlayerColor, Position> homes;
    private ObservableSet<Position> highlighted;
    private List<Push> insertionPoints = List.of();
    private Consumer<Push> onInsertionClicked = push -> { };
    private Consumer<Position> onFieldClicked = field -> { };
    /** Keyboard position; created with the first board. */
    private BoardCursor cursor;
    /** Whether the keyboard frame is shown: after a key, until the next click. */
    private boolean keyboardInUse;

    /** Size of one cell at the last layout, 0 before the first one. */
    private double cell;

    BoardView() {
        getStyleClass().add("board-view");
        getChildren().add(canvas);
        board.addListener(this::redraw);
        selectedPush.addListener(this::redraw);
        blockedPush.addListener(this::redraw);
        target.addListener(this::redraw);
        insertionEnabled.addListener(this::redraw);
        canvas.setOnMouseClicked(this::clicked);
        canvas.setOnMouseMoved(this::moved);
        setFocusTraversable(true);
        setAccessibleText("Spielfeld");
        setAccessibleHelp("Pfeiltasten bewegen die Auswahl über Felder und Einschubpfeile, "
                + "Eingabe oder Leertaste wählt.");
        focusedProperty().addListener(this::redraw);
        addEventHandler(KeyEvent.KEY_PRESSED, this::keyPressed);
    }

    ObjectProperty<Board> boardProperty() {
        return board;
    }

    ObjectProperty<Push> selectedPushProperty() {
        return selectedPush;
    }

    ObjectProperty<Push> blockedPushProperty() {
        return blockedPush;
    }

    ObjectProperty<Treasure> targetProperty() {
        return target;
    }

    BooleanProperty insertionEnabledProperty() {
        return insertionEnabled;
    }

    void setFigures(ObservableMap<PlayerColor, Position> figures) {
        this.figures = figures;
        figures.addListener((MapChangeListener<PlayerColor, Position>) change -> requestLayout());
        requestLayout();
    }

    void setHomes(ObservableMap<PlayerColor, Position> homes) {
        this.homes = homes;
        homes.addListener((MapChangeListener<PlayerColor, Position>) change -> requestLayout());
        requestLayout();
    }

    void setHighlighted(ObservableSet<Position> highlighted) {
        this.highlighted = highlighted;
        highlighted.addListener((SetChangeListener<Position>) change -> requestLayout());
        requestLayout();
    }

    void setInsertionPoints(List<Push> insertionPoints) {
        this.insertionPoints = List.copyOf(insertionPoints);
        requestLayout();
    }

    void setOnInsertionClicked(Consumer<Push> handler) {
        onInsertionClicked = Objects.requireNonNull(handler, "Handler");
    }

    void setOnFieldClicked(Consumer<Position> handler) {
        onFieldClicked = Objects.requireNonNull(handler, "Handler");
    }

    @Override
    protected double computePrefWidth(double height) {
        return 600;
    }

    @Override
    protected double computePrefHeight(double width) {
        return 600;
    }

    @Override
    protected void layoutChildren() {
        Board current = board.get();
        if (current == null) {
            canvas.setWidth(0);
            canvas.setHeight(0);
            cell = 0;
            return;
        }
        if (cursor == null) {
            cursor = new BoardCursor(current.rows(), current.cols());
        } else {
            cursor.resize(current.rows(), current.cols());
        }
        double width = getWidth() - snappedLeftInset() - snappedRightInset();
        double height = getHeight() - snappedTopInset() - snappedBottomInset();
        cell = Math.floor(Math.min(width / (current.cols() + 2),
                height / (current.rows() + 2)));
        cell = Math.max(cell, 1);
        canvas.setWidth(cell * (current.cols() + 2));
        canvas.setHeight(cell * (current.rows() + 2));
        canvas.relocate(snappedLeftInset() + (width - canvas.getWidth()) / 2,
                snappedTopInset() + (height - canvas.getHeight()) / 2);
        draw(current);
    }

    private void redraw(Observable observable) {
        requestLayout();
    }

    private void draw(Board current) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());

        Tile[][] tiles = current.tiles();
        for (int row = 0; row < current.rows(); row++) {
            for (int col = 0; col < current.cols(); col++) {
                TilePainter.paintTile(g, tiles[row][col], x(col), y(row), cell);
                if (target.get() != null && target.get().equals(tiles[row][col].treasure())) {
                    TilePainter.paintTarget(g, x(col), y(row), cell);
                }
            }
        }
        if (homes != null) {
            homes.forEach((color, position) -> TilePainter.paintHome(
                    g, color, x(position.column()), y(position.row()), cell));
        }
        Push selected = selectedPush.get();
        if (selected != null) {
            paintMovedLine(g, current, selected);
        }
        if (highlighted != null) {
            for (Position field : highlighted) {
                if (current.contains(field)) {
                    TilePainter.paintReachable(g, x(field.column()), y(field.row()), cell);
                }
            }
        }

        for (Push push : insertionPoints) {
            Position at = arrowCell(current, push);
            TilePainter.ArrowState state;
            if (push.equals(blockedPush.get())) {
                state = TilePainter.ArrowState.BLOCKED;
            } else if (push.equals(selected)) {
                state = TilePainter.ArrowState.SELECTED;
            } else if (insertionEnabled.get()) {
                state = TilePainter.ArrowState.ENABLED;
            } else {
                state = TilePainter.ArrowState.DISABLED;
            }
            TilePainter.paintArrow(g, push.direction(), state, x(at.column()), y(at.row()), cell);
        }

        if (figures != null) {
            figures.forEach((color, position) -> {
                double[] offset = quadrant(color);
                double cx = x(position.column()) + cell / 2 + offset[0] * cell;
                double cy = y(position.row()) + cell / 2 + offset[1] * cell;
                TilePainter.paintFigure(g, color, cx, cy, cell * FIGURE_RADIUS);
            });
        }

        if (keyboardInUse && isFocused() && cursor != null) {
            cursor.position().ifPresent(at ->
                    TilePainter.paintKeyboardFrame(g, x(at.column()), y(at.row()), cell));
        }
    }

    private void paintMovedLine(GraphicsContext g, Board current, Push push) {
        switch (push.direction()) {
            case LEFT, RIGHT -> TilePainter.paintMovedLine(g, x(0), y(push.index()),
                    cell * current.cols(), cell);
            default -> TilePainter.paintMovedLine(g, x(push.index()), y(0), cell,
                    cell * current.rows());
        }
    }

    private void clicked(MouseEvent event) {
        Board current = board.get();
        if (current == null || cell <= 0) {
            return;
        }
        requestFocus();
        keyboardInUse = false;
        Position field = cellAt(event.getX(), event.getY());
        if (cursor != null) {
            // The keyboard continues where the mouse clicked.
            cursor.place(field);
        }
        choose(current, field);
        requestLayout();
    }

    private void keyPressed(KeyEvent event) {
        Board current = board.get();
        if (current == null || cursor == null) {
            return;
        }
        Direction direction = switch (event.getCode()) {
            case UP, KP_UP -> Direction.UP;
            case DOWN, KP_DOWN -> Direction.DOWN;
            case LEFT, KP_LEFT -> Direction.LEFT;
            case RIGHT, KP_RIGHT -> Direction.RIGHT;
            default -> null;
        };
        boolean choose = event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.SPACE;
        boolean frameShown = keyboardInUse && cursor.position().isPresent();
        if (direction == null && (!choose || !frameShown)) {
            // Without the frame, Enter still fires the default button ("Einschieben").
            return;
        }
        event.consume();
        keyboardInUse = true;
        if (cursor.position().isEmpty()) {
            cursor.placeAtStart(highlighted == null ? List.of() : highlighted,
                    choosableArrowCells(current));
        } else if (frameShown && direction != null) {
            cursor.move(direction);
        } else if (frameShown) {
            cursor.position().ifPresent(at -> choose(current, at));
        }
        // Otherwise the first arrow key only shows where the frame is.
        requestLayout();
    }

    /** Acts on a cell like a click: a field is chosen as target, an arrow as insertion point. */
    private void choose(Board current, Position field) {
        if (current.contains(field)) {
            onFieldClicked.accept(field);
        } else {
            insertionAt(current, field).ifPresent(onInsertionClicked);
        }
    }

    private List<Position> choosableArrowCells(Board current) {
        if (!insertionEnabled.get()) {
            return List.of();
        }
        return insertionPoints.stream()
                .filter(push -> !push.equals(blockedPush.get()))
                .map(push -> arrowCell(current, push))
                .toList();
    }

    private void moved(MouseEvent event) {
        Board current = board.get();
        if (current == null || cell <= 0) {
            return;
        }
        Position field = cellAt(event.getX(), event.getY());
        boolean clickable = (highlighted != null && highlighted.contains(field))
                || (insertionEnabled.get() && insertionAt(current, field)
                        .filter(push -> !push.equals(blockedPush.get())).isPresent());
        canvas.setCursor(clickable ? Cursor.HAND : Cursor.DEFAULT);
    }

    private Position cellAt(double px, double py) {
        return new Position((int) Math.floor(py / cell) - 1, (int) Math.floor(px / cell) - 1);
    }

    private Optional<Push> insertionAt(Board current, Position field) {
        return insertionPoints.stream()
                .filter(push -> arrowCell(current, push).equals(field))
                .findFirst();
    }

    /** Returns the cell of the ring around the board where the arrow of a push is drawn. */
    private static Position arrowCell(Board current, Push push) {
        return switch (push.direction()) {
            case RIGHT -> new Position(push.index(), -1);
            case LEFT -> new Position(push.index(), current.cols());
            case DOWN -> new Position(-1, push.index());
            case UP -> new Position(current.rows(), push.index());
        };
    }

    /** Places every figure in its own quarter of the tile, matching its start corner (A-06). */
    private static double[] quadrant(PlayerColor color) {
        return switch (color) {
            case RED -> new double[] {-FIGURE_OFFSET, -FIGURE_OFFSET};
            case BLUE -> new double[] {FIGURE_OFFSET, FIGURE_OFFSET};
            case GREEN -> new double[] {FIGURE_OFFSET, -FIGURE_OFFSET};
            case YELLOW -> new double[] {-FIGURE_OFFSET, FIGURE_OFFSET};
        };
    }

    private double x(int col) {
        return (col + 1) * cell;
    }

    private double y(int row) {
        return (row + 1) * cell;
    }
}

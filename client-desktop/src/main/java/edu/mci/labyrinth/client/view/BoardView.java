package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.Tile;
import java.util.List;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.MapChangeListener;
import javafx.collections.ObservableMap;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;

/**
 * Draws a board of any allowed size with a ring of insertion arrows around it (F-305).
 *
 * <p>The tile size follows the available space, so a 15 x 15 board stays readable at
 * 1280 x 720 pixels (Pflichtenheft 3.3).
 */
final class BoardView extends Region {

    /** Fraction of a tile used for the radius of a figure. */
    private static final double FIGURE_RADIUS = 0.15;

    /** Distance of a figure from the tile center, as fraction of a tile. */
    private static final double FIGURE_OFFSET = 0.25;

    private final Canvas canvas = new Canvas();
    private final ObjectProperty<Board> board = new SimpleObjectProperty<>();
    private ObservableMap<PlayerColor, Position> figures;
    private ObservableMap<PlayerColor, Position> homes;
    private List<Push> insertionPoints = List.of();

    BoardView() {
        getStyleClass().add("board-view");
        getChildren().add(canvas);
        board.addListener((obs, old, value) -> requestLayout());
    }

    ObjectProperty<Board> boardProperty() {
        return board;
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

    void setInsertionPoints(List<Push> insertionPoints) {
        this.insertionPoints = List.copyOf(insertionPoints);
        requestLayout();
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
            return;
        }
        double width = getWidth() - snappedLeftInset() - snappedRightInset();
        double height = getHeight() - snappedTopInset() - snappedBottomInset();
        double cell = Math.floor(Math.min(width / (current.cols() + 2),
                height / (current.rows() + 2)));
        cell = Math.max(cell, 1);
        canvas.setWidth(cell * (current.cols() + 2));
        canvas.setHeight(cell * (current.rows() + 2));
        canvas.relocate(snappedLeftInset() + (width - canvas.getWidth()) / 2,
                snappedTopInset() + (height - canvas.getHeight()) / 2);
        draw(current, cell);
    }

    private void draw(Board current, double cell) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());

        Tile[][] tiles = current.tiles();
        for (int row = 0; row < current.rows(); row++) {
            for (int col = 0; col < current.cols(); col++) {
                TilePainter.paintTile(g, tiles[row][col], x(col, cell), y(row, cell), cell);
            }
        }
        if (homes != null) {
            homes.forEach((color, position) -> TilePainter.paintHome(
                    g, color, x(position.column(), cell), y(position.row(), cell), cell));
        }

        for (Push push : insertionPoints) {
            int row;
            int col;
            switch (push.direction()) {
                case RIGHT -> {
                    row = push.index();
                    col = -1;
                }
                case LEFT -> {
                    row = push.index();
                    col = current.cols();
                }
                case DOWN -> {
                    row = -1;
                    col = push.index();
                }
                default -> {
                    row = current.rows();
                    col = push.index();
                }
            }
            TilePainter.paintArrow(g, push.direction(), x(col, cell), y(row, cell), cell);
        }

        if (figures != null) {
            figures.forEach((color, position) -> {
                double[] offset = quadrant(color);
                double cx = x(position.column(), cell) + cell / 2 + offset[0] * cell;
                double cy = y(position.row(), cell) + cell / 2 + offset[1] * cell;
                TilePainter.paintFigure(g, color, cx, cy, cell * FIGURE_RADIUS);
            });
        }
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

    private static double x(int col, double cell) {
        return (col + 1) * cell;
    }

    private static double y(int row, double cell) {
        return (row + 1) * cell;
    }
}

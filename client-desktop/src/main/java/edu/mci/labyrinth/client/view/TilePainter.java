package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.Treasure;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * Draws tiles, figures, start corners and insertion arrows with own shapes (2.4).
 *
 * <p>Figures differ in color and shape, so players can be told apart without color vision
 * (NF-07): red circle, blue square, green triangle, yellow diamond.
 */
final class TilePainter {

    private static final Color WALL = Color.web("#3b4252");
    private static final Color FIXED_WALL = Color.web("#262c37");
    private static final Color PATH = Color.web("#ece3cf");
    private static final Color RIVET = Color.web("#8a94a6");
    private static final Color TREASURE = Color.web("#e3b341");
    private static final Color TREASURE_TEXT = Color.web("#3d2e05");
    private static final Color BONUS = Color.web("#8e6bd8");
    private static final Color BONUS_TEXT = Color.WHITE;
    private static final Color ARROW = Color.web("#8a94a6");
    private static final Color OUTLINE = Color.web("#1b1f27");

    private TilePainter() {
    }

    static Color playerColor(PlayerColor color) {
        return switch (color) {
            case RED -> Color.web("#d64545");
            case BLUE -> Color.web("#3a78d6");
            case GREEN -> Color.web("#3fa34d");
            case YELLOW -> Color.web("#e8c33a");
        };
    }

    static void paintTile(GraphicsContext g, Tile tile, double x, double y, double size) {
        double inset = Math.max(1, size * 0.04);
        double arc = size * 0.14;
        g.setFill(tile.fixed() ? FIXED_WALL : WALL);
        g.fillRoundRect(x + inset, y + inset, size - 2 * inset, size - 2 * inset, arc, arc);

        double width = size * 0.38;
        double cx = x + size / 2;
        double cy = y + size / 2;
        double top = y + inset;
        double left = x + inset;
        double bottom = y + size - inset;
        double right = x + size - inset;
        g.setFill(PATH);
        g.fillRect(cx - width / 2, cy - width / 2, width, width);
        for (Direction opening : tile.openings()) {
            switch (opening) {
                case UP -> g.fillRect(cx - width / 2, top, width, cy - top);
                case DOWN -> g.fillRect(cx - width / 2, cy, width, bottom - cy);
                case LEFT -> g.fillRect(left, cy - width / 2, cx - left, width);
                case RIGHT -> g.fillRect(cx, cy - width / 2, right - cx, width);
            }
        }

        if (tile.fixed()) {
            double r = size * 0.035;
            double off = size * 0.15;
            g.setFill(RIVET);
            g.fillOval(x + off - r, y + off - r, 2 * r, 2 * r);
            g.fillOval(x + size - off - r, y + off - r, 2 * r, 2 * r);
            g.fillOval(x + off - r, y + size - off - r, 2 * r, 2 * r);
            g.fillOval(x + size - off - r, y + size - off - r, 2 * r, 2 * r);
        }
        if (tile.treasure() != null) {
            paintTreasure(g, tile.treasure(), cx, cy, size);
        }
        if (tile.bonus() != null) {
            paintBonus(g, tile.bonus(), cx, cy, size);
        }
    }

    private static void paintTreasure(GraphicsContext g, Treasure treasure, double cx, double cy,
            double size) {
        double r = size * 0.21;
        g.setFill(TREASURE);
        g.fillOval(cx - r, cy - r, 2 * r, 2 * r);
        g.setStroke(TREASURE_TEXT);
        g.setLineWidth(Math.max(1, size * 0.025));
        g.strokeOval(cx - r, cy - r, 2 * r, 2 * r);
        paintLabel(g, GameSymbols.treasureLabel(treasure), TREASURE_TEXT, cx, cy, size);
    }

    private static void paintBonus(GraphicsContext g, BonusType bonus, double cx, double cy,
            double size) {
        double half = size * 0.19;
        g.setFill(BONUS);
        g.fillRoundRect(cx - half, cy - half, 2 * half, 2 * half, size * 0.1, size * 0.1);
        paintLabel(g, GameSymbols.bonusLabel(bonus), BONUS_TEXT, cx, cy, size);
    }

    private static void paintLabel(GraphicsContext g, String text, Color color, double cx,
            double cy, double size) {
        g.setFill(color);
        g.setFont(Font.font(Font.getDefault().getFamily(), FontWeight.BOLD, size * 0.2));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(text, cx, cy);
    }

    static void paintHome(GraphicsContext g, PlayerColor color, double x, double y, double size) {
        double line = Math.max(2, size * 0.07);
        double inset = Math.max(1, size * 0.04) + line / 2;
        g.setStroke(playerColor(color));
        g.setLineWidth(line);
        g.strokeRoundRect(x + inset, y + inset, size - 2 * inset, size - 2 * inset,
                size * 0.14, size * 0.14);
    }

    static void paintFigure(GraphicsContext g, PlayerColor color, double cx, double cy,
            double r) {
        g.setFill(playerColor(color));
        g.setStroke(OUTLINE);
        g.setLineWidth(Math.max(1, r * 0.22));
        switch (color) {
            case RED -> {
                g.fillOval(cx - r, cy - r, 2 * r, 2 * r);
                g.strokeOval(cx - r, cy - r, 2 * r, 2 * r);
            }
            case BLUE -> {
                double s = r * 0.88;
                g.fillRect(cx - s, cy - s, 2 * s, 2 * s);
                g.strokeRect(cx - s, cy - s, 2 * s, 2 * s);
            }
            case GREEN -> {
                double[] xs = {cx, cx + r * 1.05, cx - r * 1.05};
                double[] ys = {cy - r * 1.05, cy + r * 0.8, cy + r * 0.8};
                g.fillPolygon(xs, ys, 3);
                g.strokePolygon(xs, ys, 3);
            }
            case YELLOW -> {
                double[] xs = {cx, cx + r * 1.1, cx, cx - r * 1.1};
                double[] ys = {cy - r * 1.1, cy, cy + r * 1.1, cy};
                g.fillPolygon(xs, ys, 4);
                g.strokePolygon(xs, ys, 4);
            }
        }
    }

    static void paintArrow(GraphicsContext g, Direction direction, double x, double y,
            double size) {
        double cx = x + size / 2;
        double cy = y + size / 2;
        double a = size * 0.22;
        double[] xs;
        double[] ys;
        switch (direction) {
            case RIGHT -> {
                xs = new double[] {cx + a, cx - a, cx - a};
                ys = new double[] {cy, cy - a, cy + a};
            }
            case LEFT -> {
                xs = new double[] {cx - a, cx + a, cx + a};
                ys = new double[] {cy, cy - a, cy + a};
            }
            case DOWN -> {
                xs = new double[] {cx, cx - a, cx + a};
                ys = new double[] {cy + a, cy - a, cy - a};
            }
            default -> {
                xs = new double[] {cx, cx - a, cx + a};
                ys = new double[] {cy - a, cy + a, cy + a};
            }
        }
        g.setFill(ARROW);
        g.fillPolygon(xs, ys, 3);
    }
}

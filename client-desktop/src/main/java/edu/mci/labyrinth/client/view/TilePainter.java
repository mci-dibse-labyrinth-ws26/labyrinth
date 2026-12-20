package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.Treasure;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * Draws tiles, figures, start corners, insertion arrows and the marks of the move input with
 * own shapes (2.4).
 *
 * <p>Figures differ in color and shape, so players can be told apart without color vision
 * (NF-07): red circle, blue square, green triangle, yellow diamond.
 */
final class TilePainter {

    /** How an insertion arrow is shown. */
    enum ArrowState {

        /** Not the own push phase. */
        DISABLED,

        /** Can be chosen. */
        ENABLED,

        /** Chosen for the preview. */
        SELECTED,

        /** Blocked by the last push (A-08). */
        BLOCKED
    }

    private static final Color WALL = Color.web("#3b4252");
    private static final Color FIXED_WALL = Color.web("#262c37");
    private static final Color PATH = Color.web("#ece3cf");
    private static final Color RIVET = Color.web("#8a94a6");
    private static final Color TREASURE = Color.web("#e3b341");
    private static final Color TREASURE_TEXT = Color.web("#3d2e05");
    private static final Color BONUS = Color.web("#8e6bd8");
    private static final Color BONUS_TEXT = Color.WHITE;
    private static final Color ARROW_DISABLED = Color.web("#4c5566");
    private static final Color ARROW = Color.web("#c9d1dd");
    private static final Color ARROW_SELECTED = Color.web("#e3b341");
    private static final Color ARROW_BLOCKED = Color.web("#ff8a80");
    private static final Color OUTLINE = Color.web("#1b1f27");
    private static final Color REACHABLE_FILL = Color.web("#5cd18a", 0.28);
    private static final Color REACHABLE_LINE = Color.web("#5cd18a");
    private static final Color MOVED_LINE = Color.web("#e3b341", 0.85);
    private static final Color TARGET_RING = Color.web("#e3b341");
    private static final Color KEYBOARD_FRAME = Color.WHITE;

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

    static void paintArrow(GraphicsContext g, Direction direction, ArrowState state, double x,
            double y, double size) {
        double cx = x + size / 2;
        double cy = y + size / 2;
        double a = size * (state == ArrowState.SELECTED ? 0.28 : 0.22);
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
        g.setFill(switch (state) {
            case DISABLED -> ARROW_DISABLED;
            case ENABLED -> ARROW;
            case SELECTED -> ARROW_SELECTED;
            case BLOCKED -> ARROW_DISABLED;
        });
        g.fillPolygon(xs, ys, 3);
        if (state == ArrowState.SELECTED) {
            double inset = Math.max(1, size * 0.08);
            g.setStroke(ARROW_SELECTED);
            g.setLineWidth(Math.max(1.5, size * 0.05));
            g.strokeRoundRect(x + inset, y + inset, size - 2 * inset, size - 2 * inset,
                    size * 0.2, size * 0.2);
        } else if (state == ArrowState.BLOCKED) {
            double c = size * 0.26;
            g.setStroke(ARROW_BLOCKED);
            g.setLineWidth(Math.max(2, size * 0.08));
            g.strokeLine(cx - c, cy - c, cx + c, cy + c);
            g.strokeLine(cx - c, cy + c, cx + c, cy - c);
        }
    }

    static void paintReachable(GraphicsContext g, double x, double y, double size) {
        double inset = Math.max(1, size * 0.04);
        double arc = size * 0.14;
        g.setFill(REACHABLE_FILL);
        g.fillRoundRect(x + inset, y + inset, size - 2 * inset, size - 2 * inset, arc, arc);
        g.setStroke(REACHABLE_LINE);
        g.setLineWidth(Math.max(1.5, size * 0.045));
        double line = inset + size * 0.03;
        g.strokeRoundRect(x + line, y + line, size - 2 * line, size - 2 * line, arc, arc);
    }

    static void paintMovedLine(GraphicsContext g, double x, double y, double width,
            double height) {
        g.setStroke(MOVED_LINE);
        g.setLineWidth(2);
        g.setLineDashes(6, 4);
        g.strokeRect(x + 1, y + 1, width - 2, height - 2);
        g.setLineDashes((double[]) null);
    }

    /**
     * Frames the cell under the keyboard cursor: white with a dark edge, so it stands out on
     * light paths, dark walls, highlighted fields and arrows alike (NF-07).
     */
    static void paintKeyboardFrame(GraphicsContext g, double x, double y, double size) {
        double line = Math.max(2, size * 0.07);
        double inset = line / 2 + 1;
        double arc = size * 0.16;
        g.setStroke(OUTLINE);
        g.setLineWidth(line + 2);
        g.strokeRoundRect(x + inset, y + inset, size - 2 * inset, size - 2 * inset, arc, arc);
        g.setStroke(KEYBOARD_FRAME);
        g.setLineWidth(line);
        g.strokeRoundRect(x + inset, y + inset, size - 2 * inset, size - 2 * inset, arc, arc);
    }

    static void paintTarget(GraphicsContext g, double x, double y, double size) {
        double r = size * 0.3;
        g.setStroke(TARGET_RING);
        g.setLineWidth(Math.max(1.5, size * 0.05));
        g.setLineDashes(size * 0.08, size * 0.06);
        g.strokeOval(x + size / 2 - r, y + size / 2 - r, 2 * r, 2 * r);
        g.setLineDashes((double[]) null);
    }

    static void paintRotateIcon(GraphicsContext g, double size, boolean clockwise) {
        double c = size / 2;
        double r = size * 0.3;
        g.clearRect(0, 0, size, size);
        g.setStroke(ARROW);
        g.setFill(ARROW);
        g.setLineWidth(Math.max(1.5, size * 0.1));
        // Three quarters of a circle, open at the top; the head sits at the end of the turn.
        g.strokeArc(c - r, c - r, 2 * r, 2 * r, 135, 270, ArcType.OPEN);
        double end = Math.toRadians(clockwise ? 135 : 45);
        double px = c + r * Math.cos(end);
        double py = c - r * Math.sin(end);
        double dx = clockwise ? Math.sin(end) : -Math.sin(end);
        double dy = clockwise ? Math.cos(end) : -Math.cos(end);
        double length = size * 0.3;
        double half = size * 0.2;
        g.fillPolygon(
                new double[] {px + dx * length, px - dy * half, px + dy * half},
                new double[] {py + dy * length, py + dx * half, py - dx * half}, 3);
    }
}

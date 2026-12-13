package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.viewmodel.GameViewModel;
import java.util.function.Function;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * List entry of a player: figure symbol, name with color and a detail line (F-304, F-305).
 */
final class PlayerCell extends ListCell<PlayerInfo> {

    private static final double ICON_SIZE = 22;

    private final Function<PlayerInfo, String> details;
    private final Canvas icon = new Canvas(ICON_SIZE, ICON_SIZE);
    private final Label name = new Label();
    private final Label detail = new Label();
    private final HBox content;

    PlayerCell(Function<PlayerInfo, String> details) {
        this.details = details;
        detail.getStyleClass().add("tag");
        content = new HBox(10, icon, new VBox(1, name, detail));
        content.getStyleClass().add("player-cell");
    }

    @Override
    protected void updateItem(PlayerInfo player, boolean empty) {
        super.updateItem(player, empty);
        if (empty || player == null) {
            setGraphic(null);
            setText(null);
            return;
        }
        GraphicsContext g = icon.getGraphicsContext2D();
        g.clearRect(0, 0, ICON_SIZE, ICON_SIZE);
        TilePainter.paintFigure(g, player.color(), ICON_SIZE / 2, ICON_SIZE / 2, ICON_SIZE * 0.36);
        name.setText(player.name() + " (" + GameViewModel.colorName(player.color()) + ")");
        detail.setText(details.apply(player));
        setText(null);
        setGraphic(content);
    }
}

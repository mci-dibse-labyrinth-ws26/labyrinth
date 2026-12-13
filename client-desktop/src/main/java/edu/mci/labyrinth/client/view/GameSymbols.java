package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Treasure;
import java.util.List;

/**
 * Own short labels for treasures and bonuses; the client uses no original artwork (2.4).
 *
 * <p>Each treasure gets a two-letter label that is unique among all 24 treasures, so it stays
 * readable on a 15 x 15 board. Later the labels can be replaced by own pixel graphics.
 */
final class GameSymbols {

    /** Labels in the order of {@link Treasure#NAMES}. */
    private static final List<String> TREASURE_LABELS = List.of(
            "Sl", "Kr", "Tr", "Ri", "Ke", "Sw", "He", "Bu", "Ka", "Ko", "La", "Ju",
            "Mü", "Ze", "Am", "To", "Kz", "Sa", "Fe", "Ha", "Ma", "Tk", "Fd", "Gl");

    private GameSymbols() {
    }

    static String treasureLabel(Treasure treasure) {
        return TREASURE_LABELS.get(treasure.id());
    }

    static String bonusLabel(BonusType bonus) {
        return switch (bonus) {
            case BEAM -> "Be";
            case SWAP -> "Ta";
            case PUSH_FIXED -> "Fx";
            case PUSH_TWICE -> "2×";
        };
    }

    static String bonusName(BonusType bonus) {
        return switch (bonus) {
            case BEAM -> "Beamen";
            case SWAP -> "Tauschen";
            case PUSH_FIXED -> "Feste Gänge schieben";
            case PUSH_TWICE -> "Zweimal schieben";
        };
    }
}

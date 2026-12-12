package edu.mci.labyrinth.client.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Treasure;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-305")
class GameSymbolsTest {

    @Test
    void givesEveryTreasureAUniqueShortLabel() {
        Set<String> labels = new HashSet<>();
        for (int id = 0; id < Treasure.NAMES.size(); id++) {
            String label = GameSymbols.treasureLabel(Treasure.of(id));
            assertEquals(2, label.length(), Treasure.NAMES.get(id));
            labels.add(label);
        }
        assertEquals(Treasure.NAMES.size(), labels.size());
    }

    @Test
    void givesEveryBonusALabelAndAName() {
        long distinct = Arrays.stream(BonusType.values()).map(GameSymbols::bonusLabel).distinct()
                .count();
        assertEquals(BonusType.values().length, distinct);
        for (BonusType bonus : BonusType.values()) {
            assertFalse(GameSymbols.bonusName(bonus).isBlank(), bonus.name());
        }
    }
}

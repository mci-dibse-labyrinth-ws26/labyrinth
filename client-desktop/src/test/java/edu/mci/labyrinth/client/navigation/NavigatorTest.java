package edu.mci.labyrinth.client.navigation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("M-03")
class NavigatorTest {

    @Test
    void startsWithTheGivenScreen() {
        Navigator navigator = new Navigator(Screen.CONNECTION);

        assertEquals(Screen.CONNECTION, navigator.currentScreen());
        assertFalse(navigator.canGoBackProperty().get());
    }

    @Test
    void reachesEveryScreenInOrder() {
        Navigator navigator = new Navigator(Screen.CONNECTION);

        navigator.goTo(Screen.LOGIN);
        navigator.goTo(Screen.LOBBY);
        navigator.goTo(Screen.GAME);

        assertEquals(Screen.GAME, navigator.currentScreenProperty().get());
        assertTrue(navigator.canGoBackProperty().get());
    }

    @Test
    void goesBackToThePreviousScreen() {
        Navigator navigator = new Navigator(Screen.CONNECTION);
        navigator.goTo(Screen.LOGIN);

        navigator.goBack();

        assertEquals(Screen.CONNECTION, navigator.currentScreen());
        assertFalse(navigator.canGoBackProperty().get());
    }

    @Test
    void ignoresGoBackOnTheFirstScreen() {
        Navigator navigator = new Navigator(Screen.CONNECTION);

        navigator.goBack();

        assertEquals(Screen.CONNECTION, navigator.currentScreen());
    }

    @Test
    void doesNotRememberTheSameScreenTwice() {
        Navigator navigator = new Navigator(Screen.CONNECTION);
        navigator.goTo(Screen.LOGIN);
        navigator.goTo(Screen.LOGIN);

        navigator.goBack();

        assertEquals(Screen.CONNECTION, navigator.currentScreen());
    }

    @Test
    void resetForgetsEarlierScreens() {
        Navigator navigator = new Navigator(Screen.CONNECTION);
        navigator.goTo(Screen.LOGIN);
        navigator.goTo(Screen.LOBBY);

        navigator.resetTo(Screen.CONNECTION);

        assertEquals(Screen.CONNECTION, navigator.currentScreen());
        assertFalse(navigator.canGoBackProperty().get());
    }

    @Test
    void everyScreenHasATitle() {
        for (Screen screen : Screen.values()) {
            assertFalse(screen.title().isBlank(), screen.name());
        }
    }
}

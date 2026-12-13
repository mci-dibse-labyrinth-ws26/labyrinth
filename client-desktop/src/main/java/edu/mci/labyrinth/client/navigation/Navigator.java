package edu.mci.labyrinth.client.navigation;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;

/**
 * Keeps track of the screen the client shows and of the way back.
 *
 * <p>View models change the screen only through this class, so navigation can be tested
 * without a window (AE-7). The window listens to {@link #currentScreenProperty()} and loads
 * the matching view.
 */
public final class Navigator {

    private final ReadOnlyObjectWrapper<Screen> currentScreen;
    private final ReadOnlyBooleanWrapper canGoBack = new ReadOnlyBooleanWrapper(false);
    private final Deque<Screen> history = new ArrayDeque<>();

    /**
     * Creates a navigator that shows the given screen first.
     *
     * @param start the first screen
     */
    public Navigator(Screen start) {
        currentScreen = new ReadOnlyObjectWrapper<>(Objects.requireNonNull(start, "Start screen"));
    }

    /**
     * Returns the screen that is shown now.
     *
     * @return the current screen
     */
    public Screen currentScreen() {
        return currentScreen.get();
    }

    /**
     * Returns the observable current screen.
     *
     * @return read-only property of the current screen
     */
    public ReadOnlyObjectProperty<Screen> currentScreenProperty() {
        return currentScreen.getReadOnlyProperty();
    }

    /**
     * Returns whether {@link #goBack()} leads to an earlier screen.
     *
     * @return read-only property, {@code true} if there is an earlier screen
     */
    public ReadOnlyBooleanProperty canGoBackProperty() {
        return canGoBack.getReadOnlyProperty();
    }

    /**
     * Shows another screen and remembers the current one for {@link #goBack()}.
     *
     * <p>Going to the screen that is already shown changes nothing.
     *
     * @param screen the screen to show
     */
    public void goTo(Screen screen) {
        Objects.requireNonNull(screen, "Screen");
        if (screen == currentScreen.get()) {
            return;
        }
        history.push(currentScreen.get());
        show(screen);
    }

    /**
     * Returns to the screen shown before. Without an earlier screen nothing happens.
     */
    public void goBack() {
        if (!history.isEmpty()) {
            show(history.pop());
        }
    }

    /**
     * Shows a screen and forgets all earlier screens, for example after leaving a game.
     *
     * @param screen the screen to show
     */
    public void resetTo(Screen screen) {
        Objects.requireNonNull(screen, "Screen");
        history.clear();
        show(screen);
    }

    private void show(Screen screen) {
        currentScreen.set(screen);
        canGoBack.set(!history.isEmpty());
    }
}

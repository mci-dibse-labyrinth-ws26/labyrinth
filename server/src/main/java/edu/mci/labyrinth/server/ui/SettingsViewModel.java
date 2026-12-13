package edu.mci.labyrinth.server.ui;

import edu.mci.labyrinth.server.config.ServerSettings;
import edu.mci.labyrinth.server.config.SettingKey;
import edu.mci.labyrinth.server.config.SettingsError;
import edu.mci.labyrinth.server.config.SettingsValidator;
import edu.mci.labyrinth.server.config.ValidationResult;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * State and logic of the settings form (F-201, F-202).
 *
 * <p>The form binds its text fields to {@link #text(SettingKey)} and its check box to
 * {@link #autostartProperty()}. {@link #submit()} checks the values with
 * {@link SettingsValidator}; rejected values appear with their reason in {@link #errors()}.
 * The view model uses only JavaFX properties, not controls, so it is tested without a window.
 */
public final class SettingsViewModel {

    private final Map<SettingKey, StringProperty> texts = new EnumMap<>(SettingKey.class);
    private final BooleanProperty autostart = new SimpleBooleanProperty();
    private final ObservableList<String> errors = FXCollections.observableArrayList();

    /**
     * Creates a form filled with the given settings.
     *
     * @param initial the settings shown first, usually loaded from {@code server.properties}
     */
    public SettingsViewModel(ServerSettings initial) {
        for (SettingKey key : SettingKey.values()) {
            if (key != SettingKey.AUTOSTART) {
                texts.put(key, new SimpleStringProperty(""));
            }
        }
        load(initial);
    }

    /**
     * Fills the form with the given settings and clears the errors.
     *
     * @param settings the settings to show
     */
    public void load(ServerSettings settings) {
        settings.toValues().forEach((key, value) -> {
            if (key == SettingKey.AUTOSTART) {
                autostart.set(Boolean.parseBoolean(value));
            } else {
                texts.get(key).set(value);
            }
        });
        errors.clear();
    }

    /**
     * Returns the text of a field.
     *
     * @param key the setting
     * @return the property bound to the text field
     * @throws IllegalArgumentException for {@link SettingKey#AUTOSTART}, which is a check box
     */
    public StringProperty text(SettingKey key) {
        StringProperty property = texts.get(key);
        if (property == null) {
            throw new IllegalArgumentException(key + " has no text field");
        }
        return property;
    }

    /**
     * Returns whether autostart is selected.
     *
     * @return the property bound to the check box
     */
    public BooleanProperty autostartProperty() {
        return autostart;
    }

    /**
     * Returns the reasons of the last rejected submit, one line per value.
     *
     * @return the error lines; empty after a successful submit
     */
    public ObservableList<String> errors() {
        return errors;
    }

    /**
     * Checks the entered values.
     *
     * @return the settings if all values are valid; otherwise empty, and {@link #errors()}
     *     lists every rejected value with its reason (F-202)
     */
    public Optional<ServerSettings> submit() {
        Map<SettingKey, String> values = new EnumMap<>(SettingKey.class);
        texts.forEach((key, property) -> values.put(key, property.get()));
        values.put(SettingKey.AUTOSTART, Boolean.toString(autostart.get()));

        ValidationResult result = SettingsValidator.validate(values);
        errors.setAll(result.errors().stream().map(SettingsError::describe).toList());
        return result.settings();
    }
}

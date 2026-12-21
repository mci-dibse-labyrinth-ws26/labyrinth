package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.client.viewmodel.LoginViewModel;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/**
 * Binds the login view to its view model (F-303).
 */
final class LoginController {

    private final LoginViewModel viewModel;

    @FXML
    private Label serverLabel;
    @FXML
    private TextField usernameField;
    @FXML
    private Label hintLabel;
    @FXML
    private Label errorLabel;
    @FXML
    private Button loginButton;

    LoginController(LoginViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @FXML
    private void initialize() {
        serverLabel.textProperty().bind(viewModel.serverDescriptionProperty());
        usernameField.textProperty().bindBidirectional(viewModel.usernameProperty());
        usernameField.disableProperty().bind(viewModel.busyProperty());
        hintLabel.textProperty().bind(viewModel.hintProperty());
        errorLabel.textProperty().bind(viewModel.errorMessageProperty());
        errorLabel.visibleProperty().bind(viewModel.errorMessageProperty().isNotEmpty());
        errorLabel.managedProperty().bind(errorLabel.visibleProperty());
        loginButton.disableProperty().bind(viewModel.canLoginProperty().not());
        Platform.runLater(usernameField::requestFocus);
    }

    @FXML
    private void login() {
        viewModel.login();
    }

    @FXML
    private void back() {
        viewModel.back();
    }
}

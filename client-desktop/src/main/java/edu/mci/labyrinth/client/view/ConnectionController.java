package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.viewmodel.ConnectionViewModel;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;

/**
 * Binds the connection view to its view model (F-301, F-302, F-105).
 */
final class ConnectionController {

    private final ConnectionViewModel viewModel;

    @FXML
    private TextField directoryField;
    @FXML
    private TableView<ServerEntry> serverTable;
    @FXML
    private TableColumn<ServerEntry, String> nameColumn;
    @FXML
    private TableColumn<ServerEntry, String> addressColumn;
    @FXML
    private TableColumn<ServerEntry, String> statusColumn;
    @FXML
    private TableColumn<ServerEntry, String> playersColumn;
    @FXML
    private Button refreshButton;
    @FXML
    private Label statusLabel;
    @FXML
    private Button connectSelectedButton;
    @FXML
    private TextField hostField;
    @FXML
    private TextField portField;
    @FXML
    private Button connectDirectButton;

    ConnectionController(ConnectionViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @FXML
    private void initialize() {
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().name()));
        addressColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().address()));
        statusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().status()));
        playersColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().currentPlayers() + " / " + c.getValue().maxPlayers()));

        directoryField.textProperty().bindBidirectional(viewModel.directoryUrlProperty());
        refreshButton.disableProperty().bind(viewModel.loadingProperty());
        serverTable.setItems(viewModel.servers());
        serverTable.setPlaceholder(new Label("Keine Server gefunden"));
        serverTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, server) -> viewModel.selectedServerProperty().set(server));
        serverTable.setRowFactory(table -> {
            TableRow<ServerEntry> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2
                        && !row.isEmpty()) {
                    viewModel.connectToSelected();
                }
            });
            return row;
        });

        statusLabel.textProperty().bind(viewModel.statusMessageProperty());
        connectSelectedButton.disableProperty()
                .bind(viewModel.canConnectToSelectedProperty().not());
        hostField.textProperty().bindBidirectional(viewModel.hostProperty());
        portField.textProperty().bindBidirectional(viewModel.portProperty());
        connectDirectButton.disableProperty().bind(viewModel.canConnectDirectlyProperty().not());
    }

    @FXML
    private void refresh() {
        viewModel.refresh();
    }

    @FXML
    private void connectToSelected() {
        viewModel.connectToSelected();
    }

    @FXML
    private void connectDirectly() {
        viewModel.connectDirectly();
    }
}

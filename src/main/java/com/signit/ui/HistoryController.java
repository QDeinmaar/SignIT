package com.signit.ui;

import com.signit.model.HistoryRecord;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.util.List;

/**
 * Screen 5: History — searchable audit log of all signing and verification operations.
 */
public class HistoryController extends AbstractScreenController {

    private final TextField searchField = new TextField();
    private final ComboBox<String> operationFilter = new ComboBox<>();
    private final TableView<HistoryRecord> historyTable = new TableView<>();
    private FilteredList<HistoryRecord> filteredRecords;

    public HistoryController(AppContext context) {
        super(context);
        buildUi();
    }

    private void buildUi() {
        VBox header = createHeader(
                "Document History",
                "Immutable local audit trail of signed documents and cryptographic verification results."
        );

        searchField.setPromptText("Search by document name, hash, or details...");
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchField.textProperty().addListener((obs, o, n) -> applyFilters());

        operationFilter.setItems(FXCollections.observableArrayList("ALL", "SIGN", "VERIFY"));
        operationFilter.setValue("ALL");
        operationFilter.setOnAction(e -> applyFilters());

        Button refreshBtn = new Button("Refresh");
        refreshBtn.getStyleClass().add("btn-secondary");
        refreshBtn.setOnAction(e -> onScreenShown());

        HBox filterRow = new HBox(12, searchField, operationFilter, refreshBtn);
        filterRow.setAlignment(Pos.CENTER_LEFT);

        configureTable();
        VBox.setVgrow(historyTable, Priority.ALWAYS);

        VBox card = createCard(filterRow, historyTable);
        VBox.setVgrow(card, Priority.ALWAYS);

        root.getChildren().addAll(header, card);
    }

    @SuppressWarnings("unchecked")
    private void configureTable() {
        historyTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        historyTable.setPlaceholder(new Label("No history records found."));

        TableColumn<HistoryRecord, String> dateCol = new TableColumn<>("OPERATION DATE");
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(UiFormatters.formatInstant(c.getValue().getCreatedAt())));
        dateCol.setPrefWidth(155);

        TableColumn<HistoryRecord, String> docCol = new TableColumn<>("DOCUMENT NAME");
        docCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDocumentName()));

        TableColumn<HistoryRecord, String> opCol = new TableColumn<>("OPERATION TYPE");
        opCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getOperationType().name()));
        opCol.setPrefWidth(120);

        TableColumn<HistoryRecord, String> statusCol = new TableColumn<>("VERIFICATION STATUS");
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        statusCol.setPrefWidth(140);
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    return;
                }
                Label badge = new Label(item);
                if ("VALID".equals(item) || "SUCCESS".equals(item)) {
                    badge.getStyleClass().add("badge-valid");
                } else {
                    badge.getStyleClass().add("badge-invalid");
                }
                setGraphic(badge);
            }
        });

        TableColumn<HistoryRecord, String> hashCol = new TableColumn<>("SHA-256");
        hashCol.setCellValueFactory(c -> new SimpleStringProperty(UiFormatters.truncateHash(c.getValue().getDocumentHash())));

        TableColumn<HistoryRecord, String> detailsCol = new TableColumn<>("DETAILS");
        detailsCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDetails()));

        historyTable.getColumns().addAll(dateCol, docCol, opCol, statusCol, hashCol, detailsCol);
    }

    private void applyFilters() {
        if (filteredRecords == null) {
            return;
        }
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();
        String op = operationFilter.getValue();

        filteredRecords.setPredicate(rec -> {
            boolean matchesOp = "ALL".equals(op) || rec.getOperationType().name().equals(op);
            if (!matchesOp) {
                return false;
            }
            if (query.isEmpty()) {
                return true;
            }
            return (rec.getDocumentName() != null && rec.getDocumentName().toLowerCase().contains(query))
                    || (rec.getDocumentHash() != null && rec.getDocumentHash().toLowerCase().contains(query))
                    || (rec.getDetails() != null && rec.getDetails().toLowerCase().contains(query));
        });
    }

    @Override
    public void onScreenShown() {
        try {
            List<HistoryRecord> all = context.getHistoryRepository().findAll();
            filteredRecords = new FilteredList<>(FXCollections.observableArrayList(all), p -> true);
            historyTable.setItems(filteredRecords);
            applyFilters();
        } catch (SQLException e) {
            context.showToast("Failed to load history: " + e.getMessage(), true);
        }
    }
}

package com.signit.ui;

import com.signit.model.HistoryRecord;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.util.List;

/**
 * Screen 1: Dashboard — security overview, metrics, recent activity, and quick actions.
 */
public class DashboardController extends AbstractScreenController {

    private final Label signedCountLabel = new Label("0");
    private final Label verifiedCountLabel = new Label("0");
    private final Label failedCountLabel = new Label("0");
    private final TableView<HistoryRecord> recentTable = new TableView<>();

    public DashboardController(AppContext context) {
        super(context);
        buildUi();
    }

    private void buildUi() {
        VBox header = createHeader(
                "Security Operations Dashboard",
                "Real-time cryptographic signing metrics, verification telemetry, and quick actions."
        );

        // Stat Cards
        HBox statsRow = new HBox(16,
                buildStatCard("TOTAL SIGNED DOCUMENTS", signedCountLabel, "#00E5FF"),
                buildStatCard("TOTAL VERIFIED DOCUMENTS", verifiedCountLabel, "#10B981"),
                buildStatCard("FAILED VERIFICATION ATTEMPTS", failedCountLabel, "#EF4444")
        );

        // Quick Actions Card
        Label actionsTitle = new Label("Quick Actions");
        actionsTitle.getStyleClass().add("section-header");

        Button signBtn = new Button("Sign Document");
        signBtn.getStyleClass().add("btn-primary");
        signBtn.setOnAction(e -> context.navigateTo(ScreenId.SIGN_DOCUMENT));

        Button verifyBtn = new Button("Verify Document");
        verifyBtn.getStyleClass().add("btn-secondary");
        verifyBtn.setOnAction(e -> context.navigateTo(ScreenId.VERIFY_DOCUMENT));

        Button keysBtn = new Button("Manage Keys");
        keysBtn.getStyleClass().add("btn-secondary");
        keysBtn.setOnAction(e -> context.navigateTo(ScreenId.KEY_MANAGEMENT));

        Button batchBtn = new Button("Batch Processing");
        batchBtn.getStyleClass().add("btn-secondary");
        batchBtn.setOnAction(e -> context.navigateTo(ScreenId.BATCH_PROCESSING));

        HBox actionButtons = new HBox(12, signBtn, verifyBtn, keysBtn, batchBtn);
        actionButtons.setAlignment(Pos.CENTER_LEFT);
        VBox quickActionsCard = createCard(actionsTitle, actionButtons);

        // Recent Activity Table
        Label recentTitle = new Label("Recent Activity");
        recentTitle.getStyleClass().add("section-header");

        configureRecentTable();
        VBox.setVgrow(recentTable, Priority.ALWAYS);
        VBox recentCard = createCard(recentTitle, recentTable);
        VBox.setVgrow(recentCard, Priority.ALWAYS);

        root.getChildren().addAll(header, statsRow, quickActionsCard, recentCard);
    }

    private VBox buildStatCard(String labelText, Label valueLabel, String accentHex) {
        Label title = new Label(labelText);
        title.getStyleClass().add("stat-label");

        valueLabel.getStyleClass().add("stat-value");
        valueLabel.setStyle("-fx-text-fill: " + accentHex + ";");

        VBox card = new VBox(8, title, valueLabel);
        card.getStyleClass().add("stat-card");
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    @SuppressWarnings("unchecked")
    private void configureRecentTable() {
        recentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        recentTable.setPlaceholder(new Label("No cryptographic operations recorded yet."));

        TableColumn<HistoryRecord, String> dateCol = new TableColumn<>("TIMESTAMP");
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(UiFormatters.formatInstant(c.getValue().getCreatedAt())));
        dateCol.setPrefWidth(155);

        TableColumn<HistoryRecord, String> docCol = new TableColumn<>("DOCUMENT");
        docCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDocumentName()));

        TableColumn<HistoryRecord, String> opCol = new TableColumn<>("OPERATION");
        opCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getOperationType().name()));
        opCol.setPrefWidth(100);

        TableColumn<HistoryRecord, String> statusCol = new TableColumn<>("STATUS");
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        statusCol.setPrefWidth(110);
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

        TableColumn<HistoryRecord, String> detailsCol = new TableColumn<>("DETAILS");
        detailsCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDetails()));

        recentTable.getColumns().addAll(dateCol, opCol, docCol, statusCol, detailsCol);
    }

    @Override
    public void onScreenShown() {
        try {
            long signed = context.getHistoryRepository().countSignedDocuments();
            long verified = context.getHistoryRepository().countVerifiedDocuments();
            long failed = context.getHistoryRepository().countFailedVerifications();
            List<HistoryRecord> recent = context.getHistoryRepository().findRecent(10);

            signedCountLabel.setText(String.valueOf(signed));
            verifiedCountLabel.setText(String.valueOf(verified));
            failedCountLabel.setText(String.valueOf(failed));
            recentTable.setItems(FXCollections.observableArrayList(recent));
        } catch (SQLException e) {
            context.showToast("Failed to load dashboard metrics: " + e.getMessage(), true);
        }
    }
}

package com.signit.ui;

import com.signit.model.BatchItem;
import com.signit.model.KeyRecord;
import com.signit.task.AbstractDocumentTask;
import com.signit.task.SignDocumentTask;
import com.signit.task.VerifyDocumentTask;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.ProgressBarTableCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Screen 6: Batch Processing — multithreaded concurrent signing or verification of multiple documents.
 */
public class BatchProcessingController extends AbstractScreenController {

    private final ComboBox<String> modeCombo = new ComboBox<>();
    private final ComboBox<KeyRecord> keyCombo = new ComboBox<>();
    private final PasswordField passphraseField = new PasswordField();
    private final Button selectFilesBtn = new Button("Select Documents");
    private final Button selectOutDirBtn = new Button("Output Folder");
    private final Button startBtn = new Button("Start Concurrent Batch");
    private final Button clearBtn = new Button("Clear");
    private final Label summaryLabel = new Label("Select files and choose Sign or Verify mode.");

    private final ObservableList<BatchItem> batchItems = FXCollections.observableArrayList();
    private final TableView<BatchItem> batchTable = new TableView<>(batchItems);
    private Path outputDirectory;

    public BatchProcessingController(AppContext context) {
        super(context);
        buildUi();
    }

    private void buildUi() {
        VBox header = createHeader(
                "Batch Processing",
                "Execute multithreaded RSA-PSS signing or verification across multiple documents simultaneously."
        );

        modeCombo.setItems(FXCollections.observableArrayList("CONCURRENT SIGN", "CONCURRENT VERIFY"));
        modeCombo.setValue("CONCURRENT SIGN");
        modeCombo.setOnAction(e -> onModeChanged());

        keyCombo.setPromptText("Select key...");
        HBox.setHgrow(keyCombo, Priority.ALWAYS);
        keyCombo.setMaxWidth(Double.MAX_VALUE);

        passphraseField.setPromptText("Private key passphrase (for signing)");
        passphraseField.setPrefWidth(220);

        HBox configRow = new HBox(12, modeCombo, keyCombo, passphraseField);
        configRow.setAlignment(Pos.CENTER_LEFT);

        selectFilesBtn.getStyleClass().add("btn-secondary");
        selectFilesBtn.setOnAction(e -> selectFiles());

        selectOutDirBtn.getStyleClass().add("btn-secondary");
        selectOutDirBtn.setOnAction(e -> selectOutputDirectory());

        startBtn.getStyleClass().add("btn-primary");
        startBtn.setOnAction(e -> startBatch());

        clearBtn.getStyleClass().add("btn-secondary");
        clearBtn.setOnAction(e -> {
            batchItems.clear();
            summaryLabel.setText("Queue cleared.");
        });

        HBox btnRow = new HBox(12, selectFilesBtn, selectOutDirBtn, startBtn, clearBtn);
        btnRow.setAlignment(Pos.CENTER_LEFT);

        summaryLabel.getStyleClass().add("mono-text");

        VBox controlsCard = createCard(configRow, btnRow, summaryLabel);

        configureTable();
        VBox.setVgrow(batchTable, Priority.ALWAYS);
        VBox tableCard = createCard(batchTable);
        VBox.setVgrow(tableCard, Priority.ALWAYS);

        root.getChildren().addAll(header, controlsCard, tableCard);
    }

    @SuppressWarnings("unchecked")
    private void configureTable() {
        batchTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        batchTable.setPlaceholder(new Label("No documents queued for batch processing."));

        TableColumn<BatchItem, String> nameCol = new TableColumn<>("DOCUMENT");
        nameCol.setCellValueFactory(c -> c.getValue().fileNameProperty());

        TableColumn<BatchItem, String> opCol = new TableColumn<>("OPERATION");
        opCol.setCellValueFactory(c -> c.getValue().operationProperty());
        opCol.setPrefWidth(100);

        TableColumn<BatchItem, Double> progCol = new TableColumn<>("PROGRESS");
        progCol.setCellValueFactory(c -> c.getValue().progressProperty().asObject());
        progCol.setCellFactory(ProgressBarTableCell.forTableColumn());
        progCol.setPrefWidth(150);

        TableColumn<BatchItem, String> statusCol = new TableColumn<>("STATUS");
        statusCol.setCellValueFactory(c -> c.getValue().statusProperty());
        statusCol.setPrefWidth(115);
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    return;
                }
                Label badge = new Label(item);
                if ("SIGNED".equals(item) || "VALID".equals(item)) {
                    badge.getStyleClass().add("badge-valid");
                } else if ("INVALID".equals(item) || "FAILED".equals(item)) {
                    badge.getStyleClass().add("badge-invalid");
                } else {
                    badge.getStyleClass().add("badge-info");
                }
                setGraphic(badge);
            }
        });

        TableColumn<BatchItem, String> detailsCol = new TableColumn<>("RESULT DETAILS");
        detailsCol.setCellValueFactory(c -> c.getValue().detailsProperty());

        batchTable.getColumns().addAll(nameCol, opCol, progCol, statusCol, detailsCol);
    }

    private void onModeChanged() {
        boolean signMode = "CONCURRENT SIGN".equals(modeCombo.getValue());
        passphraseField.setDisable(!signMode);
        selectOutDirBtn.setDisable(!signMode);
        refreshKeys();
    }

    private void selectFiles() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Multiple Documents");
        if ("CONCURRENT VERIFY".equals(modeCombo.getValue())) {
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("SignIt Packages (*.signit)", "*.signit"));
        }
        List<File> files = chooser.showOpenMultipleDialog(context.getPrimaryStage());
        if (files != null && !files.isEmpty()) {
            String op = "CONCURRENT SIGN".equals(modeCombo.getValue()) ? "SIGN" : "VERIFY";
            for (File f : files) {
                batchItems.add(new BatchItem(f.toPath(), op));
            }
            if (outputDirectory == null) {
                outputDirectory = files.get(0).toPath().getParent();
            }
            summaryLabel.setText("Queued " + batchItems.size() + " document(s).");
        }
    }

    private void selectOutputDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Select Output Folder for Signed Packages");
        File dir = chooser.showDialog(context.getPrimaryStage());
        if (dir != null) {
            outputDirectory = dir.toPath();
            summaryLabel.setText("Output folder: " + outputDirectory);
        }
    }

    private void startBatch() {
        if (batchItems.isEmpty()) {
            context.showToast("Add documents to the batch queue first.", true);
            return;
        }
        KeyRecord key = keyCombo.getValue();
        if (key == null) {
            context.showToast("Select a cryptographic key.", true);
            return;
        }

        boolean signMode = "CONCURRENT SIGN".equals(modeCombo.getValue());
        PrivateKey unlockedPrivateKey = null;
        if (signMode) {
            char[] passphrase = passphraseField.getText().toCharArray();
            if (passphrase.length == 0) {
                context.showToast("Enter the private key passphrase.", true);
                return;
            }
            try {
                unlockedPrivateKey = context.getKeyManagerService()
                        .decryptPrivateKeyFromPem(key.getEncryptedPrivateKeyPem(), passphrase);
            } catch (Exception e) {
                context.showToast("Invalid passphrase: " + e.getMessage(), true);
                return;
            }
            if (outputDirectory == null) {
                outputDirectory = batchItems.get(0).getInputPath().getParent();
            }
        }

        startBtn.setDisable(true);
        summaryLabel.setText("Running multithreaded batch across " + batchItems.size() + " document(s)...");

        List<AbstractDocumentTask> tasks = new ArrayList<>();
        for (BatchItem item : batchItems) {
            if (signMode) {
                tasks.add(new SignDocumentTask(
                        item,
                        context.getHistoryRepository(),
                        context.getPackageService(),
                        key,
                        unlockedPrivateKey,
                        outputDirectory,
                        (prog, st) -> Platform.runLater(() -> {
                            item.setProgress(prog);
                            item.setStatus(st);
                        })
                ));
            } else {
                tasks.add(new VerifyDocumentTask(
                        item,
                        context.getHistoryRepository(),
                        context.getPackageService(),
                        key,
                        (prog, st) -> Platform.runLater(() -> {
                            item.setProgress(prog);
                            item.setStatus(st);
                        })
                ));
            }
        }

        context.getBatchService().executeAll(tasks).thenAccept(results -> Platform.runLater(() -> {
            long ok = results.stream().filter(r -> "SIGNED".equals(r.getStatus()) || "VALID".equals(r.getStatus())).count();
            long fail = results.size() - ok;
            summaryLabel.setText(String.format("Batch Complete — Total: %d | Passed: %d | Failed/Invalid: %d",
                    results.size(), ok, fail));
            startBtn.setDisable(false);
            passphraseField.clear();
            context.showToast("Batch processing finished (" + ok + "/" + results.size() + " succeeded).", fail > 0);
        })).exceptionally(ex -> {
            Platform.runLater(() -> {
                startBtn.setDisable(false);
                context.showToast("Batch error: " + ex.getMessage(), true);
            });
            return null;
        });
    }

    private void refreshKeys() {
        try {
            boolean signMode = "CONCURRENT SIGN".equals(modeCombo.getValue());
            List<KeyRecord> keys = signMode
                    ? context.getKeyRepository().findSigningKeys()
                    : context.getKeyRepository().findAll();
            keyCombo.setItems(FXCollections.observableArrayList(keys));
            if (!keys.isEmpty()) {
                keyCombo.getSelectionModel().selectFirst();
            }
        } catch (SQLException e) {
            context.showToast("Failed to load keys: " + e.getMessage(), true);
        }
    }

    @Override
    public void onScreenShown() {
        refreshKeys();
    }
}

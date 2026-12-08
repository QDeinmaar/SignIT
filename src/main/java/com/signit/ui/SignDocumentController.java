package com.signit.ui;

import com.signit.crypto.SignedPackageService;
import com.signit.model.HistoryRecord;
import com.signit.model.KeyRecord;
import com.signit.model.SignedPackageManifest;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressBar;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.PrivateKey;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Screen 2: Sign Document — drag-and-drop upload, metadata inspection, RSA-PSS SHA-256 signing,
 * and .signit package export.
 */
public class SignDocumentController extends AbstractScreenController {

    private final Label dropHintLabel = new Label("Drag & drop a document here, or click Browse File");
    private final Label docNameValue = new Label("-");
    private final Label docSizeValue = new Label("-");
    private final Label docFormatValue = new Label("-");
    private final Label docHashValue = new Label("-");

    private final ComboBox<KeyRecord> keyComboBox = new ComboBox<>();
    private final PasswordField passphraseField = new PasswordField();
    private final Button signButton = new Button("Sign Document (RSA-PSS + SHA-256)");
    private final Button exportButton = new Button("Download / Export Signed Package (.signit)");
    private final ProgressBar progressBar = new ProgressBar(0);
    private final Label statusLabel = new Label("Ready");

    private Path selectedDocument;
    private Path generatedPackage;

    public SignDocumentController(AppContext context) {
        super(context);
        buildUi();
    }

    private void buildUi() {
        VBox header = createHeader(
                "Sign Document",
                "Create a tamper-evident .signit package using RSASSA-PSS and SHA-256."
        );

        // Drag and Drop Zone
        VBox dropZone = new VBox(8);
        dropZone.setAlignment(Pos.CENTER);
        dropZone.getStyleClass().add("drop-zone");

        dropHintLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #E2E8F0;");
        Label dropSub = new Label("Supports PDF, DOCX, TXT, PNG, ZIP, or any binary file");
        dropSub.getStyleClass().add("screen-subtitle");

        Button browseBtn = new Button("Browse File");
        browseBtn.getStyleClass().add("btn-secondary");
        browseBtn.setOnAction(e -> chooseFile());

        dropZone.getChildren().addAll(dropHintLabel, dropSub, browseBtn);
        dropZone.setOnMouseClicked(e -> chooseFile());

        dropZone.setOnDragOver(event -> {
            if (event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
                dropZone.getStyleClass().add("drop-zone-active");
            }
            event.consume();
        });
        dropZone.setOnDragExited(event -> {
            dropZone.getStyleClass().remove("drop-zone-active");
            event.consume();
        });
        dropZone.setOnDragDropped(event -> {
            Dragboard db = event.getDragboard();
            boolean success = false;
            if (db.hasFiles() && !db.getFiles().isEmpty()) {
                loadDocument(db.getFiles().get(0).toPath());
                success = true;
            }
            event.setDropCompleted(success);
            event.consume();
        });

        // Document Info Card
        Label infoTitle = new Label("Document Metadata");
        infoTitle.getStyleClass().add("section-header");

        GridPane infoGrid = new GridPane();
        infoGrid.setHgap(24);
        infoGrid.setVgap(8);
        infoGrid.add(mutedLabel("Document Name:"), 0, 0);
        infoGrid.add(docNameValue, 1, 0);
        infoGrid.add(mutedLabel("Size:"), 0, 1);
        infoGrid.add(docSizeValue, 1, 1);
        infoGrid.add(mutedLabel("Format:"), 0, 2);
        infoGrid.add(docFormatValue, 1, 2);
        infoGrid.add(mutedLabel("SHA-256 Digest:"), 0, 3);
        docHashValue.getStyleClass().add("mono-text");
        infoGrid.add(docHashValue, 1, 3);
        VBox infoCard = createCard(infoTitle, infoGrid);

        // Signing Controls Card
        Label signTitle = new Label("Cryptographic Signing Key");
        signTitle.getStyleClass().add("section-header");

        keyComboBox.setPromptText("Select RSA private key...");
        keyComboBox.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(keyComboBox, Priority.ALWAYS);

        passphraseField.setPromptText("Enter private key passphrase");
        passphraseField.setPrefWidth(260);

        HBox keyRow = new HBox(12, keyComboBox, passphraseField);

        signButton.getStyleClass().add("btn-primary");
        signButton.setDisable(true);
        signButton.setOnAction(e -> performSigning());

        exportButton.getStyleClass().add("btn-secondary");
        exportButton.setDisable(true);
        exportButton.setOnAction(e -> exportPackage());

        HBox btnRow = new HBox(12, signButton, exportButton);

        progressBar.setMaxWidth(Double.MAX_VALUE);
        statusLabel.getStyleClass().add("mono-text");

        VBox signCard = createCard(signTitle, keyRow, btnRow, progressBar, statusLabel);

        root.getChildren().addAll(header, dropZone, infoCard, signCard);
    }

    private Label mutedLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("screen-subtitle");
        return l;
    }

    private void chooseFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Document to Sign");
        File file = chooser.showOpenDialog(context.getPrimaryStage());
        if (file != null) {
            loadDocument(file.toPath());
        }
    }

    private void loadDocument(Path path) {
        if (!Files.isRegularFile(path)) {
            context.showToast("Please select a valid file.", true);
            return;
        }
        try {
            selectedDocument = path;
            generatedPackage = null;
            exportButton.setDisable(true);
            progressBar.setProgress(0);

            String name = path.getFileName().toString();
            long size = Files.size(path);
            String format = SignedPackageService.extractFormat(name);

            docNameValue.setText(name);
            docSizeValue.setText(UiFormatters.formatBytes(size) + " (" + size + " bytes)");
            docFormatValue.setText(format);
            docHashValue.setText("Computing SHA-256...");
            signButton.setDisable(false);
            statusLabel.setText("Document loaded. Ready to sign.");

            CompletableFuture.supplyAsync(() -> {
                try {
                    return context.getSigner().hashFile(path);
                } catch (Exception e) {
                    return "Error: " + e.getMessage();
                }
            }).thenAccept(hash -> Platform.runLater(() -> docHashValue.setText(hash)));
        } catch (Exception e) {
            context.showToast("Failed to read document: " + e.getMessage(), true);
        }
    }

    private void performSigning() {
        KeyRecord selectedKey = keyComboBox.getValue();
        if (selectedDocument == null || selectedKey == null) {
            context.showToast("Select both a document and a signing key.", true);
            return;
        }
        char[] passphrase = passphraseField.getText().toCharArray();
        if (passphrase.length == 0) {
            context.showToast("Please enter the private key passphrase.", true);
            return;
        }

        signButton.setDisable(true);
        exportButton.setDisable(true);
        progressBar.setProgress(0.25);
        statusLabel.setText("Unlocking private key and computing RSA-PSS signature...");

        CompletableFuture.runAsync(() -> {
            try {
                PrivateKey privateKey = context.getKeyManagerService()
                        .decryptPrivateKeyFromPem(selectedKey.getEncryptedPrivateKeyPem(), passphrase);

                Platform.runLater(() -> {
                    progressBar.setProgress(0.65);
                    statusLabel.setText("Packaging .signit archive...");
                });

                Path tempPackage = Files.createTempFile("signit-", ".signit");
                SignedPackageManifest manifest = context.getPackageService()
                        .createSignedPackage(selectedDocument, tempPackage, selectedKey, privateKey);

                context.getHistoryRepository().save(new HistoryRecord(
                        manifest.getDocumentName(),
                        selectedDocument.toAbsolutePath().toString(),
                        manifest.getDocumentSize(),
                        manifest.getSha256Hash(),
                        HistoryRecord.OperationType.SIGN,
                        HistoryRecord.Status.SUCCESS,
                        selectedKey.getFingerprint(),
                        "Signed with " + selectedKey.getAlias() + " (" + manifest.getAlgorithm() + ")",
                        Instant.now()
                ));

                Platform.runLater(() -> {
                    generatedPackage = tempPackage;
                    progressBar.setProgress(1.0);
                    statusLabel.setText("SUCCESS: Signed package ready for export.");
                    signButton.setDisable(false);
                    exportButton.setDisable(false);
                    passphraseField.clear();
                    context.showToast("Document signed successfully!", false);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    progressBar.setProgress(0);
                    statusLabel.setText("ERROR: " + ex.getMessage());
                    signButton.setDisable(false);
                    context.showToast("Signing failed: " + ex.getMessage(), true);
                });
            }
        });
    }

    private void exportPackage() {
        if (generatedPackage == null || selectedDocument == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Signed Package");
        chooser.setInitialFileName(selectedDocument.getFileName().toString() + ".signit");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("SignIt Package (*.signit)", "*.signit"));
        File dest = chooser.showSaveDialog(context.getPrimaryStage());
        if (dest != null) {
            try {
                Files.copy(generatedPackage, dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
                statusLabel.setText("Exported to: " + dest.getAbsolutePath());
                context.showToast("Signed package exported successfully.", false);
            } catch (Exception e) {
                context.showToast("Export failed: " + e.getMessage(), true);
            }
        }
    }

    @Override
    public void onScreenShown() {
        try {
            List<KeyRecord> keys = context.getKeyRepository().findSigningKeys();
            KeyRecord prev = keyComboBox.getValue();
            keyComboBox.setItems(FXCollections.observableArrayList(keys));
            if (prev != null) {
                keys.stream().filter(k -> k.getFingerprint().equals(prev.getFingerprint()))
                        .findFirst().ifPresent(keyComboBox::setValue);
            } else if (!keys.isEmpty()) {
                keyComboBox.getSelectionModel().selectFirst();
            }
        } catch (SQLException e) {
            context.showToast("Failed to load signing keys: " + e.getMessage(), true);
        }
    }
}

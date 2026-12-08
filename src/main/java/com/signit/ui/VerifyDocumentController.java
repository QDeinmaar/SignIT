package com.signit.ui;

import com.signit.model.HistoryRecord;
import com.signit.model.KeyRecord;
import com.signit.model.SignedPackageManifest;
import com.signit.model.VerificationResult;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Screen 3: Verify Document — import .signit package, inspect manifest, select/import public key,
 * verify RSA-PSS SHA-256 signature, and export verification report.
 */
public class VerifyDocumentController extends AbstractScreenController {

    private final Label pkgDocName = new Label("-");
    private final Label pkgDocSize = new Label("-");
    private final Label pkgAlgorithm = new Label("-");
    private final Label pkgSignedAt = new Label("-");
    private final Label pkgSignerFp = new Label("-");
    private final Label pkgExpectedHash = new Label("-");

    private final ComboBox<KeyRecord> publicKeyComboBox = new ComboBox<>();
    private final Button verifyButton = new Button("Verify Signature");
    private final Button exportReportButton = new Button("Export Verification Report");

    private final VBox resultCard = new VBox(10);
    private final Label resultBadge = new Label("AWAITING VERIFICATION");
    private final Label resultMessage = new Label("Import a .signit package and click Verify Signature.");
    private final Label integrityDetails = new Label("");

    private Path selectedPackage;
    private VerificationResult lastResult;

    public VerifyDocumentController(AppContext context) {
        super(context);
        buildUi();
    }

    private void buildUi() {
        VBox header = createHeader(
                "Verify Document",
                "Inspect signed packages, validate SHA-256 integrity, and verify RSASSA-PSS signatures."
        );

        // Import Package Zone
        VBox dropZone = new VBox(8);
        dropZone.setAlignment(Pos.CENTER);
        dropZone.getStyleClass().add("drop-zone");

        Label dropTitle = new Label("Import Signed Package (.signit)");
        dropTitle.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #E2E8F0;");
        Label dropSub = new Label("Drag & drop a .signit package here, or click Browse Package");
        dropSub.getStyleClass().add("screen-subtitle");

        Button browseBtn = new Button("Browse .signit Package");
        browseBtn.getStyleClass().add("btn-secondary");
        browseBtn.setOnAction(e -> choosePackage());

        dropZone.getChildren().addAll(dropTitle, dropSub, browseBtn);
        dropZone.setOnMouseClicked(e -> choosePackage());
        dropZone.setOnDragOver(e -> {
            if (e.getDragboard().hasFiles()) {
                e.acceptTransferModes(TransferMode.COPY);
                dropZone.getStyleClass().add("drop-zone-active");
            }
            e.consume();
        });
        dropZone.setOnDragExited(e -> {
            dropZone.getStyleClass().remove("drop-zone-active");
            e.consume();
        });
        dropZone.setOnDragDropped(e -> {
            Dragboard db = e.getDragboard();
            boolean ok = false;
            if (db.hasFiles() && !db.getFiles().isEmpty()) {
                loadPackage(db.getFiles().get(0).toPath());
                ok = true;
            }
            e.setDropCompleted(ok);
            e.consume();
        });

        // Package Metadata Card
        Label metaTitle = new Label("Package & Document Information");
        metaTitle.getStyleClass().add("section-header");

        GridPane grid = new GridPane();
        grid.setHgap(20);
        grid.setVgap(8);
        grid.add(muted("Document:"), 0, 0);
        grid.add(pkgDocName, 1, 0);
        grid.add(muted("Size:"), 0, 1);
        grid.add(pkgDocSize, 1, 1);
        grid.add(muted("Algorithm:"), 0, 2);
        grid.add(pkgAlgorithm, 1, 2);
        grid.add(muted("Signed At:"), 0, 3);
        grid.add(pkgSignedAt, 1, 3);
        grid.add(muted("Signer Fingerprint:"), 0, 4);
        pkgSignerFp.getStyleClass().add("mono-text");
        grid.add(pkgSignerFp, 1, 4);
        grid.add(muted("Manifest SHA-256:"), 0, 5);
        pkgExpectedHash.getStyleClass().add("mono-text");
        grid.add(pkgExpectedHash, 1, 5);
        VBox metaCard = createCard(metaTitle, grid);

        // Public Key Selection & Verify Action
        Label keyTitle = new Label("Public Key Verification");
        keyTitle.getStyleClass().add("section-header");

        publicKeyComboBox.setPromptText("Select public key from keystore...");
        publicKeyComboBox.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(publicKeyComboBox, Priority.ALWAYS);

        Button importPubBtn = new Button("Import .pem Key");
        importPubBtn.getStyleClass().add("btn-secondary");
        importPubBtn.setOnAction(e -> importPublicKeyFile());

        HBox keyRow = new HBox(12, publicKeyComboBox, importPubBtn);

        verifyButton.getStyleClass().add("btn-primary");
        verifyButton.setDisable(true);
        verifyButton.setOnAction(e -> performVerification());

        exportReportButton.getStyleClass().add("btn-secondary");
        exportReportButton.setDisable(true);
        exportReportButton.setOnAction(e -> exportReport());

        HBox actionRow = new HBox(12, verifyButton, exportReportButton);
        VBox verifyCard = createCard(keyTitle, keyRow, actionRow);

        // Result Card
        resultCard.getStyleClass().add("card");
        resultBadge.getStyleClass().add("badge-info");
        resultMessage.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        integrityDetails.getStyleClass().add("mono-text");
        integrityDetails.setWrapText(true);
        resultCard.getChildren().addAll(resultBadge, resultMessage, integrityDetails);

        root.getChildren().addAll(header, dropZone, metaCard, verifyCard, resultCard);
    }

    private Label muted(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("screen-subtitle");
        return l;
    }

    private void choosePackage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Signed Package (.signit)");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("SignIt Package (*.signit)", "*.signit"));
        File file = chooser.showOpenDialog(context.getPrimaryStage());
        if (file != null) {
            loadPackage(file.toPath());
        }
    }

    private void loadPackage(Path path) {
        try {
            SignedPackageManifest manifest = context.getPackageService().inspectPackage(path);
            selectedPackage = path;
            lastResult = null;
            exportReportButton.setDisable(true);

            pkgDocName.setText(manifest.getDocumentName() + " (" + manifest.getDocumentFormat() + ")");
            pkgDocSize.setText(UiFormatters.formatBytes(manifest.getDocumentSize()));
            pkgAlgorithm.setText(manifest.getAlgorithm());
            pkgSignedAt.setText(manifest.getSignedAt());
            pkgSignerFp.setText(manifest.getSignerFingerprint());
            pkgExpectedHash.setText(manifest.getSha256Hash());

            // Auto-select matching public key by fingerprint if present
            Optional<KeyRecord> match = publicKeyComboBox.getItems().stream()
                    .filter(k -> k.getFingerprint().equalsIgnoreCase(manifest.getSignerFingerprint()))
                    .findFirst();
            match.ifPresent(publicKeyComboBox::setValue);

            verifyButton.setDisable(false);
            resultBadge.getStyleClass().setAll("badge-info");
            resultBadge.setText("PACKAGE LOADED");
            resultMessage.setText(match.isPresent()
                    ? "Matching signer public key auto-selected. Click Verify Signature."
                    : "Select or import the signer's public key to verify.");
            integrityDetails.setText("");
        } catch (Exception e) {
            context.showToast("Invalid .signit package: " + e.getMessage(), true);
        }
    }

    private void importPublicKeyFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import Public Key (.pem)");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PEM Public Key (*.pem, *.pub)", "*.pem", "*.pub"));
        File file = chooser.showOpenDialog(context.getPrimaryStage());
        if (file != null) {
            try {
                String pem = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                String alias = file.getName().replaceFirst("\\.[^.]+$", "");
                KeyRecord imported = context.getKeyManagerService().importPublicKeyPem(alias, pem);
                context.getKeyRepository().save(imported);
                onScreenShown();
                publicKeyComboBox.getItems().stream()
                        .filter(k -> k.getFingerprint().equals(imported.getFingerprint()))
                        .findFirst()
                        .ifPresent(publicKeyComboBox::setValue);
                context.showToast("Public key imported: " + imported.getAlias(), false);
            } catch (Exception e) {
                context.showToast("Failed to import public key: " + e.getMessage(), true);
            }
        }
    }

    private void performVerification() {
        KeyRecord key = publicKeyComboBox.getValue();
        if (selectedPackage == null || key == null) {
            context.showToast("Select both a .signit package and a public key.", true);
            return;
        }
        verifyButton.setDisable(true);
        CompletableFuture.runAsync(() -> {
            try {
                VerificationResult result = context.getPackageService().verifyPackage(selectedPackage, key);
                context.getHistoryRepository().save(new HistoryRecord(
                        result.getManifest().getDocumentName(),
                        selectedPackage.toAbsolutePath().toString(),
                        result.getManifest().getDocumentSize(),
                        result.getComputedHash(),
                        HistoryRecord.OperationType.VERIFY,
                        result.isValid() ? HistoryRecord.Status.VALID : HistoryRecord.Status.INVALID,
                        key.getFingerprint(),
                        result.getMessage(),
                        Instant.now()
                ));

                Platform.runLater(() -> {
                    lastResult = result;
                    verifyButton.setDisable(false);
                    exportReportButton.setDisable(false);

                    if (result.isValid()) {
                        resultBadge.getStyleClass().setAll("badge-valid");
                        resultBadge.setText("VALID SIGNATURE");
                    } else {
                        resultBadge.getStyleClass().setAll("badge-invalid");
                        resultBadge.setText("INVALID / TAMPERED");
                    }
                    resultMessage.setText(result.getMessage());
                    integrityDetails.setText(
                            "Hash Match: " + (result.isHashMatches() ? "PASS" : "FAIL") + "\n"
                                    + "RSA-PSS Signature: " + (result.isSignatureValid() ? "PASS" : "FAIL") + "\n"
                                    + "Computed SHA-256: " + result.getComputedHash() + "\n"
                                    + "Expected SHA-256: " + result.getExpectedHash()
                    );
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    verifyButton.setDisable(false);
                    context.showToast("Verification error: " + e.getMessage(), true);
                });
            }
        });
    }

    private void exportReport() {
        if (lastResult == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Verification Report");
        chooser.setInitialFileName(lastResult.getManifest().getDocumentName() + "-verification-report.txt");
        File dest = chooser.showSaveDialog(context.getPrimaryStage());
        if (dest != null) {
            try {
                String report = """
                        === SignIt Cryptographic Verification Report ===
                        Verified At      : %s
                        Overall Status   : %s
                        Document Name    : %s
                        Document Size    : %d bytes
                        Algorithm        : %s
                        Hash Integrity   : %s
                        RSA-PSS Check    : %s
                        Computed SHA-256 : %s
                        Expected SHA-256 : %s
                        Key Fingerprint  : %s
                        Summary          : %s
                        """.formatted(
                        lastResult.getVerifiedAt(),
                        lastResult.isValid() ? "VALID" : "INVALID",
                        lastResult.getManifest().getDocumentName(),
                        lastResult.getManifest().getDocumentSize(),
                        lastResult.getManifest().getAlgorithm(),
                        lastResult.isHashMatches() ? "PASS" : "FAIL",
                        lastResult.isSignatureValid() ? "PASS" : "FAIL",
                        lastResult.getComputedHash(),
                        lastResult.getExpectedHash(),
                        lastResult.getKeyFingerprintUsed(),
                        lastResult.getMessage()
                );
                Files.writeString(dest.toPath(), report, StandardCharsets.UTF_8);
                context.showToast("Verification report saved.", false);
            } catch (Exception e) {
                context.showToast("Failed to save report: " + e.getMessage(), true);
            }
        }
    }

    @Override
    public void onScreenShown() {
        try {
            List<KeyRecord> keys = context.getKeyRepository().findAll();
            KeyRecord prev = publicKeyComboBox.getValue();
            publicKeyComboBox.setItems(FXCollections.observableArrayList(keys));
            if (prev != null) {
                keys.stream().filter(k -> k.getFingerprint().equals(prev.getFingerprint()))
                        .findFirst().ifPresent(publicKeyComboBox::setValue);
            }
        } catch (SQLException e) {
            context.showToast("Failed to load keys: " + e.getMessage(), true);
        }
    }
}

package com.signit.ui;

import com.signit.model.KeyRecord;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Screen 4: Key Management — generate RSA key pairs, inspect SHA-256 fingerprints,
 * export public/encrypted private keys, and import existing keys.
 */
public class KeyManagementController extends AbstractScreenController {

    private final TextField aliasField = new TextField();
    private final ComboBox<Integer> keySizeCombo = new ComboBox<>();
    private final PasswordField passphraseField = new PasswordField();
    private final Button generateButton = new Button("Generate RSA Key Pair");

    private final TableView<KeyRecord> keysTable = new TableView<>();
    private final Label fingerprintDisplay = new Label("Select a key to inspect its SHA-256 fingerprint");

    public KeyManagementController(AppContext context) {
        super(context);
        buildUi();
    }

    private void buildUi() {
        VBox header = createHeader(
                "Key Management",
                "Generate RSA key pairs, inspect SHA-256 fingerprints, and securely export or import PEM keys."
        );

        // Generate Key Pair Card
        Label genTitle = new Label("Generate New RSA Key Pair");
        genTitle.getStyleClass().add("section-header");

        aliasField.setPromptText("Key alias (e.g. Corporate Signing Key)");
        HBox.setHgrow(aliasField, Priority.ALWAYS);

        keySizeCombo.setItems(FXCollections.observableArrayList(2048, 3072, 4096));
        keySizeCombo.setValue(2048);
        keySizeCombo.setPrefWidth(120);

        passphraseField.setPromptText("Encryption passphrase");
        passphraseField.setPrefWidth(220);

        generateButton.getStyleClass().add("btn-primary");
        generateButton.setOnAction(e -> generateKeyPair());

        HBox genRow = new HBox(12, aliasField, keySizeCombo, passphraseField, generateButton);
        genRow.setAlignment(Pos.CENTER_LEFT);
        VBox genCard = createCard(genTitle, genRow);

        // Keystore Table & Actions
        Label listTitle = new Label("Managed Keys");
        listTitle.getStyleClass().add("section-header");

        configureTable();
        VBox.setVgrow(keysTable, Priority.ALWAYS);

        fingerprintDisplay.getStyleClass().add("mono-text");
        fingerprintDisplay.setWrapText(true);

        Button exportPubBtn = new Button("Export Public Key");
        exportPubBtn.getStyleClass().add("btn-secondary");
        exportPubBtn.setOnAction(e -> exportSelectedPublicKey());

        Button exportPrivBtn = new Button("Export Encrypted Private Key");
        exportPrivBtn.getStyleClass().add("btn-secondary");
        exportPrivBtn.setOnAction(e -> exportSelectedPrivateKey());

        Button importPubBtn = new Button("Import Public Key");
        importPubBtn.getStyleClass().add("btn-secondary");
        importPubBtn.setOnAction(e -> importPublicKey());

        Button importPairBtn = new Button("Import Key Pair");
        importPairBtn.getStyleClass().add("btn-secondary");
        importPairBtn.setOnAction(e -> importKeyPair());

        Button deleteBtn = new Button("Delete Key");
        deleteBtn.getStyleClass().add("btn-danger");
        deleteBtn.setOnAction(e -> deleteSelectedKey());

        HBox actionRow = new HBox(10, exportPubBtn, exportPrivBtn, importPubBtn, importPairBtn, deleteBtn);

        VBox listCard = createCard(listTitle, keysTable, fingerprintDisplay, actionRow);
        VBox.setVgrow(listCard, Priority.ALWAYS);

        root.getChildren().addAll(header, genCard, listCard);
    }

    @SuppressWarnings("unchecked")
    private void configureTable() {
        keysTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        keysTable.setPlaceholder(new Label("No RSA keys in keystore. Generate or import a key."));

        TableColumn<KeyRecord, String> aliasCol = new TableColumn<>("ALIAS");
        aliasCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAlias()));

        TableColumn<KeyRecord, String> algCol = new TableColumn<>("ALGORITHM");
        algCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAlgorithm() + "-" + c.getValue().getKeySize()));
        algCol.setPrefWidth(110);

        TableColumn<KeyRecord, String> typeCol = new TableColumn<>("CAPABILITY");
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().hasPrivateKey() ? "SIGN + VERIFY" : "VERIFY ONLY"));
        typeCol.setPrefWidth(130);

        TableColumn<KeyRecord, String> fpCol = new TableColumn<>("SHA-256 FINGERPRINT");
        fpCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getShortFingerprint()));

        TableColumn<KeyRecord, String> createdCol = new TableColumn<>("CREATED");
        createdCol.setCellValueFactory(c -> new SimpleStringProperty(UiFormatters.formatInstant(c.getValue().getCreatedAt())));
        createdCol.setPrefWidth(155);

        keysTable.getColumns().addAll(aliasCol, algCol, typeCol, fpCol, createdCol);
        keysTable.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if (newV != null) {
                fingerprintDisplay.setText("SHA-256 Fingerprint: " + newV.getFingerprint());
            } else {
                fingerprintDisplay.setText("Select a key to inspect its SHA-256 fingerprint");
            }
        });
    }

    private void generateKeyPair() {
        String alias = aliasField.getText();
        Integer keySize = keySizeCombo.getValue();
        char[] passphrase = passphraseField.getText().toCharArray();

        if (alias == null || alias.isBlank()) {
            context.showToast("Please enter a key alias.", true);
            return;
        }
        if (passphrase.length < 4) {
            context.showToast("Passphrase must be at least 4 characters.", true);
            return;
        }

        generateButton.setDisable(true);
        CompletableFuture.runAsync(() -> {
            try {
                KeyRecord record = context.getKeyManagerService().generateRsaKeyPair(alias, keySize, passphrase);
                context.getKeyRepository().save(record);
                Platform.runLater(() -> {
                    aliasField.clear();
                    passphraseField.clear();
                    generateButton.setDisable(false);
                    onScreenShown();
                    context.showToast("Generated " + keySize + "-bit RSA key pair: " + record.getAlias(), false);
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    generateButton.setDisable(false);
                    context.showToast("Key generation failed: " + e.getMessage(), true);
                });
            }
        });
    }

    private void exportSelectedPublicKey() {
        KeyRecord selected = keysTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            context.showToast("Select a key first.", true);
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Public Key");
        chooser.setInitialFileName(selected.getAlias().replaceAll("\\s+", "_") + ".pub.pem");
        File dest = chooser.showSaveDialog(context.getPrimaryStage());
        if (dest != null) {
            try {
                Files.writeString(dest.toPath(), selected.getPublicKeyPem(), StandardCharsets.UTF_8);
                context.showToast("Public key exported.", false);
            } catch (Exception e) {
                context.showToast("Export failed: " + e.getMessage(), true);
            }
        }
    }

    private void exportSelectedPrivateKey() {
        KeyRecord selected = keysTable.getSelectionModel().getSelectedItem();
        if (selected == null || !selected.hasPrivateKey()) {
            context.showToast("Select a key with a private key.", true);
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Encrypted Private Key");
        chooser.setInitialFileName(selected.getAlias().replaceAll("\\s+", "_") + ".enc.key.pem");
        File dest = chooser.showSaveDialog(context.getPrimaryStage());
        if (dest != null) {
            try {
                Files.writeString(dest.toPath(), selected.getEncryptedPrivateKeyPem(), StandardCharsets.UTF_8);
                context.showToast("Encrypted private key exported.", false);
            } catch (Exception e) {
                context.showToast("Export failed: " + e.getMessage(), true);
            }
        }
    }

    private void importPublicKey() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import Public Key (.pem)");
        File file = chooser.showOpenDialog(context.getPrimaryStage());
        if (file != null) {
            try {
                String pem = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                String alias = file.getName().replaceFirst("\\.[^.]+$", "");
                KeyRecord imported = context.getKeyManagerService().importPublicKeyPem(alias, pem);
                context.getKeyRepository().save(imported);
                onScreenShown();
                context.showToast("Imported public key: " + imported.getAlias(), false);
            } catch (Exception e) {
                context.showToast("Import failed: " + e.getMessage(), true);
            }
        }
    }

    private void importKeyPair() {
        char[] passphrase = passphraseField.getText().toCharArray();
        if (passphrase.length == 0) {
            context.showToast("Enter the private key passphrase in the passphrase box before importing.", true);
            return;
        }
        FileChooser pubChooser = new FileChooser();
        pubChooser.setTitle("Step 1/2: Select Public Key (.pem)");
        File pubFile = pubChooser.showOpenDialog(context.getPrimaryStage());
        if (pubFile == null) {
            return;
        }
        FileChooser privChooser = new FileChooser();
        privChooser.setTitle("Step 2/2: Select Private Key (.pem)");
        File privFile = privChooser.showOpenDialog(context.getPrimaryStage());
        if (privFile == null) {
            return;
        }
        try {
            String pubPem = Files.readString(pubFile.toPath(), StandardCharsets.UTF_8);
            String privPem = Files.readString(privFile.toPath(), StandardCharsets.UTF_8);
            String alias = pubFile.getName().replaceFirst("\\.[^.]+$", "");
            KeyRecord imported = context.getKeyManagerService().importKeyPairPem(alias, pubPem, privPem, passphrase);
            context.getKeyRepository().save(imported);
            passphraseField.clear();
            onScreenShown();
            context.showToast("Imported key pair: " + imported.getAlias(), false);
        } catch (Exception e) {
            context.showToast("Key pair import failed: " + e.getMessage(), true);
        }
    }

    private void deleteSelectedKey() {
        KeyRecord selected = keysTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        try {
            context.getKeyRepository().deleteById(selected.getId());
            onScreenShown();
            context.showToast("Deleted key: " + selected.getAlias(), false);
        } catch (SQLException e) {
            context.showToast("Delete failed: " + e.getMessage(), true);
        }
    }

    @Override
    public void onScreenShown() {
        try {
            List<KeyRecord> keys = context.getKeyRepository().findAll();
            keysTable.setItems(FXCollections.observableArrayList(keys));
        } catch (SQLException e) {
            context.showToast("Failed to load keys: " + e.getMessage(), true);
        }
    }
}

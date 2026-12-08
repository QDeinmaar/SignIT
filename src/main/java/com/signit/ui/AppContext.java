package com.signit.ui;

import com.signit.crypto.KeyManagerService;
import com.signit.crypto.RsaPssSha256Signer;
import com.signit.crypto.SignedPackageService;
import com.signit.db.DatabaseManager;
import com.signit.db.HistoryRepository;
import com.signit.db.KeyRepository;
import com.signit.task.BatchProcessingService;
import javafx.stage.Stage;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Shared application context wiring services, repositories, and navigation.
 */
public class AppContext {
    private final Stage primaryStage;
    private final DatabaseManager databaseManager;
    private final KeyRepository keyRepository;
    private final HistoryRepository historyRepository;
    private final KeyManagerService keyManagerService;
    private final RsaPssSha256Signer signer;
    private final SignedPackageService packageService;
    private final BatchProcessingService batchService;
    private final Consumer<ScreenId> navigator;
    private final BiConsumer<String, Boolean> toastHandler;

    public AppContext(Stage primaryStage,
                      Consumer<ScreenId> navigator,
                      BiConsumer<String, Boolean> toastHandler) {
        this.primaryStage = primaryStage;
        this.databaseManager = new DatabaseManager();
        this.keyRepository = new KeyRepository(databaseManager);
        this.historyRepository = new HistoryRepository(databaseManager);
        this.keyManagerService = new KeyManagerService();
        this.signer = new RsaPssSha256Signer();
        this.packageService = new SignedPackageService(signer, keyManagerService);
        this.batchService = new BatchProcessingService();
        this.navigator = navigator;
        this.toastHandler = toastHandler;
    }

    public Stage getPrimaryStage() {
        return primaryStage;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public KeyRepository getKeyRepository() {
        return keyRepository;
    }

    public HistoryRepository getHistoryRepository() {
        return historyRepository;
    }

    public KeyManagerService getKeyManagerService() {
        return keyManagerService;
    }

    public RsaPssSha256Signer getSigner() {
        return signer;
    }

    public SignedPackageService getPackageService() {
        return packageService;
    }

    public BatchProcessingService getBatchService() {
        return batchService;
    }

    public void navigateTo(ScreenId screenId) {
        navigator.accept(screenId);
    }

    public void showToast(String message, boolean error) {
        toastHandler.accept(message, error);
    }
}

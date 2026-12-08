package com.signit;

import com.signit.crypto.KeyManagerService;
import com.signit.crypto.RsaPssSha256Signer;
import com.signit.crypto.SignedPackageService;
import com.signit.db.DatabaseManager;
import com.signit.db.HistoryRepository;
import com.signit.db.KeyRepository;
import com.signit.model.BatchItem;
import com.signit.model.KeyRecord;
import com.signit.task.AbstractDocumentTask;
import com.signit.task.BatchProcessingService;
import com.signit.task.SignDocumentTask;
import com.signit.task.VerifyDocumentTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryAndBatchTest {

    @TempDir
    Path tempDir;

    @Test
    void sqliteRepositoriesAndMultithreadedBatchSignAndVerify() throws Exception {
        DatabaseManager db = new DatabaseManager(tempDir.resolve("test-signit.db"));
        KeyRepository keyRepo = new KeyRepository(db);
        HistoryRepository historyRepo = new HistoryRepository(db);

        KeyManagerService keyManager = new KeyManagerService();
        RsaPssSha256Signer signer = new RsaPssSha256Signer();
        SignedPackageService packageService = new SignedPackageService(signer, keyManager);

        char[] pass = "BatchPass#123".toCharArray();
        KeyRecord key = keyManager.generateRsaKeyPair("BatchKey", 2048, pass);
        keyRepo.save(key);

        assertEquals(1, keyRepo.findAll().size());
        assertTrue(keyRepo.findByFingerprint(key.getFingerprint()).isPresent());

        PrivateKey privateKey = keyManager.decryptPrivateKeyFromPem(key.getEncryptedPrivateKeyPem(), pass);
        Path outDir = tempDir.resolve("signed");
        Files.createDirectories(outDir);

        List<AbstractDocumentTask> signTasks = new ArrayList<>();
        List<BatchItem> signItems = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            Path doc = tempDir.resolve("doc-" + i + ".txt");
            Files.writeString(doc, "Document payload #" + i, StandardCharsets.UTF_8);
            BatchItem item = new BatchItem(doc, "SIGN");
            signItems.add(item);
            signTasks.add(new SignDocumentTask(
                    item, historyRepo, packageService, key, privateKey, outDir,
                    (p, s) -> {
                        item.setProgress(p);
                        item.setStatus(s);
                    }
            ));
        }

        BatchProcessingService batchService = new BatchProcessingService();
        try {
            List<BatchItem> signedResults = batchService.executeAll(signTasks).get();
            assertEquals(4, signedResults.size());
            assertTrue(signedResults.stream().allMatch(i -> "SIGNED".equals(i.getStatus())));

            // Now batch verify all 4 generated packages
            List<AbstractDocumentTask> verifyTasks = new ArrayList<>();
            for (BatchItem signedItem : signedResults) {
                BatchItem vItem = new BatchItem(signedItem.getOutputPath(), "VERIFY");
                verifyTasks.add(new VerifyDocumentTask(
                        vItem, historyRepo, packageService, key,
                        (p, s) -> {
                            vItem.setProgress(p);
                            vItem.setStatus(s);
                        }
                ));
            }

            List<BatchItem> verifyResults = batchService.executeAll(verifyTasks).get();
            assertEquals(4, verifyResults.size());
            assertTrue(verifyResults.stream().allMatch(i -> "VALID".equals(i.getStatus())));

            assertEquals(4, historyRepo.countSignedDocuments());
            assertEquals(4, historyRepo.countVerifiedDocuments());
            assertEquals(0, historyRepo.countFailedVerifications());
        } finally {
            batchService.shutdown();
        }
    }
}

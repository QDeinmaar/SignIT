package com.signit.task;

import com.signit.crypto.SignedPackageService;
import com.signit.db.HistoryRepository;
import com.signit.model.BatchItem;
import com.signit.model.HistoryRecord;
import com.signit.model.KeyRecord;
import com.signit.model.VerificationResult;

import java.nio.file.Path;
import java.time.Instant;
import java.util.function.BiConsumer;

/**
 * Polymorphic {@link AbstractDocumentTask} that verifies a .signit signed package.
 */
public class VerifyDocumentTask extends AbstractDocumentTask {

    private final SignedPackageService packageService;
    private final KeyRecord keyRecord;

    public VerifyDocumentTask(BatchItem item,
                              HistoryRepository historyRepository,
                              SignedPackageService packageService,
                              KeyRecord keyRecord,
                              BiConsumer<Double, String> progressListener) {
        super(item, historyRepository, progressListener);
        this.packageService = packageService;
        this.keyRecord = keyRecord;
    }

    @Override
    protected void executeTask() throws Exception {
        Path packagePath = item.getInputPath();
        reportProgress(0.45, "VERIFYING");

        VerificationResult result = packageService.verifyPackage(packagePath, keyRecord);
        item.setDetails(result.getMessage());

        if (historyRepository != null) {
            historyRepository.save(new HistoryRecord(
                    result.getManifest().getDocumentName(),
                    packagePath.toAbsolutePath().toString(),
                    result.getManifest().getDocumentSize(),
                    result.getComputedHash(),
                    HistoryRecord.OperationType.VERIFY,
                    result.isValid() ? HistoryRecord.Status.VALID : HistoryRecord.Status.INVALID,
                    keyRecord.getFingerprint(),
                    result.getMessage(),
                    Instant.now()
            ));
        }

        reportProgress(1.0, result.isValid() ? "VALID" : "INVALID");
    }
}

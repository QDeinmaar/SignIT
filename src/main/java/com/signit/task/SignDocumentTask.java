package com.signit.task;

import com.signit.crypto.SignedPackageService;
import com.signit.db.HistoryRepository;
import com.signit.model.BatchItem;
import com.signit.model.HistoryRecord;
import com.signit.model.KeyRecord;
import com.signit.model.SignedPackageManifest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.time.Instant;
import java.util.function.BiConsumer;

/**
 * Polymorphic {@link AbstractDocumentTask} that digitally signs a document into a .signit package.
 */
public class SignDocumentTask extends AbstractDocumentTask {

    private final SignedPackageService packageService;
    private final KeyRecord keyRecord;
    private final PrivateKey privateKey;
    private final Path outputDirectory;

    public SignDocumentTask(BatchItem item,
                            HistoryRepository historyRepository,
                            SignedPackageService packageService,
                            KeyRecord keyRecord,
                            PrivateKey privateKey,
                            Path outputDirectory,
                            BiConsumer<Double, String> progressListener) {
        super(item, historyRepository, progressListener);
        this.packageService = packageService;
        this.keyRecord = keyRecord;
        this.privateKey = privateKey;
        this.outputDirectory = outputDirectory;
    }

    @Override
    protected void executeTask() throws Exception {
        Path docPath = item.getInputPath();
        reportProgress(0.35, "HASHING");

        Path outPath = outputDirectory.resolve(docPath.getFileName().toString() + ".signit");
        reportProgress(0.65, "SIGNING");

        SignedPackageManifest manifest = packageService.createSignedPackage(
                docPath, outPath, keyRecord, privateKey
        );
        item.setOutputPath(outPath);
        item.setDetails("Signed -> " + outPath.getFileName());

        if (historyRepository != null) {
            historyRepository.save(new HistoryRecord(
                    manifest.getDocumentName(),
                    docPath.toAbsolutePath().toString(),
                    Files.size(docPath),
                    manifest.getSha256Hash(),
                    HistoryRecord.OperationType.SIGN,
                    HistoryRecord.Status.SUCCESS,
                    keyRecord.getFingerprint(),
                    "Batch signed with " + keyRecord.getAlias(),
                    Instant.now()
            ));
        }

        reportProgress(1.0, "SIGNED");
    }
}

package com.signit.task;

import com.signit.db.HistoryRepository;
import com.signit.model.BatchItem;

import java.util.concurrent.Callable;
import java.util.function.BiConsumer;

/**
 * Abstract base class for document processing tasks executed concurrently in batch mode.
 * Subclasses implement {@link #executeTask()} polymorphically for signing or verification.
 */
public abstract class AbstractDocumentTask implements Callable<BatchItem> {

    protected final BatchItem item;
    protected final HistoryRepository historyRepository;
    private final BiConsumer<Double, String> progressListener;

    protected AbstractDocumentTask(BatchItem item,
                                   HistoryRepository historyRepository,
                                   BiConsumer<Double, String> progressListener) {
        this.item = item;
        this.historyRepository = historyRepository;
        this.progressListener = progressListener;
    }

    protected void reportProgress(double progress, String status) {
        if (progressListener != null) {
            progressListener.accept(progress, status);
        }
    }

    protected abstract void executeTask() throws Exception;

    @Override
    public BatchItem call() {
        try {
            reportProgress(0.10, "PROCESSING");
            executeTask();
            return item;
        } catch (Exception ex) {
            item.setDetails(ex.getMessage());
            reportProgress(1.0, "FAILED");
            return item;
        }
    }
}

package com.signit.task;

import com.signit.model.BatchItem;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Multithreaded batch execution engine using a bounded {@link ExecutorService}.
 */
public class BatchProcessingService {

    private final ExecutorService executor;

    public BatchProcessingService() {
        int threads = Math.max(2, Math.min(8, Runtime.getRuntime().availableProcessors()));
        this.executor = Executors.newFixedThreadPool(threads, runnable -> {
            Thread t = new Thread(runnable, "signit-batch-worker");
            t.setDaemon(true);
            return t;
        });
    }

    public CompletableFuture<List<BatchItem>> executeAll(List<AbstractDocumentTask> tasks) {
        return CompletableFuture.supplyAsync(() -> {
            List<Future<BatchItem>> futures = new ArrayList<>(tasks.size());
            for (AbstractDocumentTask task : tasks) {
                futures.add(executor.submit(task));
            }
            List<BatchItem> results = new ArrayList<>(tasks.size());
            for (Future<BatchItem> future : futures) {
                try {
                    results.add(future.get());
                } catch (Exception e) {
                    throw new RuntimeException("Batch worker interrupted", e);
                }
            }
            return results;
        });
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}

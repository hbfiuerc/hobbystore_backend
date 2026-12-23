package com.tungnx.hobbystore.ai.ingestion;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.ai.config.RagProperties;
import com.tungnx.hobbystore.ai.vector.VectorStore;
import com.tungnx.hobbystore.ai.vector.VectorStore.VectorStoreStats;

@Service
public class RagIndexJobService {

    private final RagIndexingService indexingService;
    private final VectorStore vectorStore;
    private final RagProperties properties;
    private final TaskExecutor taskExecutor;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicReference<IndexJobStatus> status = new AtomicReference<>(IndexJobStatus.idle());

    public RagIndexJobService(
            RagIndexingService indexingService,
            VectorStore vectorStore,
            RagProperties properties,
            @Qualifier("ragTaskExecutor") TaskExecutor taskExecutor) {
        this.indexingService = indexingService;
        this.vectorStore = vectorStore;
        this.properties = properties;
        this.taskExecutor = taskExecutor;
    }

    public boolean startFullReindex() {
        if (!properties.isEnabled() || !running.compareAndSet(false, true)) return false;
        Instant startedAt = Instant.now();
        status.set(new IndexJobStatus("RUNNING", startedAt, null, 0, null, null));
        taskExecutor.execute(() -> runJob(startedAt));
        return true;
    }

    @Scheduled(cron = "${app.rag.reindex-cron:-}")
    public void scheduledFullReindex() {
        startFullReindex();
    }

    public IndexJobStatus getStatus() {
        IndexJobStatus current = status.get();
        VectorStoreStats vectorStats = vectorStore.getStats();
        int indexedChunks = vectorStats.available()
                ? (int) Math.min(Integer.MAX_VALUE, vectorStats.pointsCount())
                : current.indexedChunks();
        return new IndexJobStatus(
                current.state(),
                current.startedAt(),
                current.finishedAt(),
                indexedChunks,
                current.indexVersion(),
                current.error(),
                properties.isEnabled(),
                vectorStats.available());
    }

    private void runJob(Instant startedAt) {
        try {
            RagIndexingService.IndexingResult result = indexingService.reindexAll();
            status.set(new IndexJobStatus(
                    "COMPLETED", startedAt, Instant.now(), result.indexedChunks(),
                    result.indexVersion(), null));
        } catch (RuntimeException ex) {
            status.set(new IndexJobStatus(
                    "FAILED", startedAt, Instant.now(), 0, null, safeMessage(ex)));
        } finally {
            running.set(false);
        }
    }

    private String safeMessage(RuntimeException ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? ex.getClass().getSimpleName() : message;
    }

    public record IndexJobStatus(
            String state,
            Instant startedAt,
            Instant finishedAt,
            int indexedChunks,
            String indexVersion,
            String error,
            boolean enabled,
            boolean vectorStoreAvailable) {

        private IndexJobStatus(
                String state, Instant startedAt, Instant finishedAt, int indexedChunks,
                String indexVersion, String error) {
            this(state, startedAt, finishedAt, indexedChunks, indexVersion, error, false, false);
        }

        static IndexJobStatus idle() {
            return new IndexJobStatus("IDLE", null, null, 0, null, null);
        }
    }
}

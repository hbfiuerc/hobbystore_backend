package com.tungnx.hobbystore.ai.vector;

import java.util.List;

import com.tungnx.hobbystore.ai.model.EmbeddedChunk;
import com.tungnx.hobbystore.ai.model.RetrievedChunk;

public interface VectorStore {

    void replaceAll(List<EmbeddedChunk> chunks, String indexVersion);

    List<RetrievedChunk> search(List<Double> queryVector, int limit);

    VectorStoreStats getStats();

    record VectorStoreStats(boolean available, long pointsCount) {

        public static VectorStoreStats unavailable() {
            return new VectorStoreStats(false, 0);
        }
    }
}

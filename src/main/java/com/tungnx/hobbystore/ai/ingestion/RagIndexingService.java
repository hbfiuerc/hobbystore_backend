package com.tungnx.hobbystore.ai.ingestion;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.ai.client.EmbeddingClient;
import com.tungnx.hobbystore.ai.model.EmbeddedChunk;
import com.tungnx.hobbystore.ai.model.KnowledgeChunk;
import com.tungnx.hobbystore.ai.vector.VectorStore;

@Service
public class RagIndexingService {

    private final List<KnowledgeProvider> knowledgeProviders;
    private final EmbeddingClient embeddingClient;
    private final VectorStore vectorStore;

    public RagIndexingService(
            List<KnowledgeProvider> knowledgeProviders,
            EmbeddingClient embeddingClient,
            VectorStore vectorStore) {
        this.knowledgeProviders = knowledgeProviders;
        this.embeddingClient = embeddingClient;
        this.vectorStore = vectorStore;
    }

    public IndexingResult reindexAll() {
        List<KnowledgeChunk> chunks = knowledgeProviders.stream()
                .flatMap(provider -> provider.loadChunks().stream())
                .toList();
        if (chunks.isEmpty()) {
            throw new IllegalStateException("Không có tài liệu nào để lập chỉ mục");
        }

        List<List<Double>> vectors = embeddingClient.embedDocuments(
                chunks.stream().map(KnowledgeChunk::content).toList());
        if (vectors.size() != chunks.size()) {
            throw new IllegalStateException("Số vector không khớp số chunk");
        }

        List<EmbeddedChunk> embedded = new ArrayList<>(chunks.size());
        for (int index = 0; index < chunks.size(); index++) {
            embedded.add(new EmbeddedChunk(chunks.get(index), vectors.get(index)));
        }
        String indexVersion = UUID.randomUUID().toString();
        vectorStore.replaceAll(embedded, indexVersion);
        return new IndexingResult(indexVersion, chunks.size());
    }

    public record IndexingResult(String indexVersion, int indexedChunks) {
    }
}

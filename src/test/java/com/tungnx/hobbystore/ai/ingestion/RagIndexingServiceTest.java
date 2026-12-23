package com.tungnx.hobbystore.ai.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tungnx.hobbystore.ai.client.EmbeddingClient;
import com.tungnx.hobbystore.ai.model.KnowledgeChunk;
import com.tungnx.hobbystore.ai.vector.VectorStore;

@ExtendWith(MockitoExtension.class)
class RagIndexingServiceTest {

    @Mock private KnowledgeProvider provider;
    @Mock private EmbeddingClient embeddingClient;
    @Mock private VectorStore vectorStore;

    @Test
    void embedsAllChunksBeforeReplacingVectorIndex() {
        KnowledgeChunk chunk = new KnowledgeChunk(
                "id", "product:1", 1L, "RX-78-2", "vi", "Nội dung", "hash", Map.of());
        when(provider.loadChunks()).thenReturn(List.of(chunk));
        when(embeddingClient.embedDocuments(List.of("Nội dung")))
                .thenReturn(List.of(List.of(0.1, 0.2)));
        RagIndexingService service = new RagIndexingService(
                List.of(provider), embeddingClient, vectorStore);

        var result = service.reindexAll();

        assertThat(result.indexedChunks()).isEqualTo(1);
        verify(vectorStore).replaceAll(anyList(), anyString());
    }
}

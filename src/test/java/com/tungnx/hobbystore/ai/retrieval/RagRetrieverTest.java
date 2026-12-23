package com.tungnx.hobbystore.ai.retrieval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tungnx.hobbystore.ai.client.EmbeddingClient;
import com.tungnx.hobbystore.ai.config.RagProperties;
import com.tungnx.hobbystore.ai.exception.RagUnavailableException;
import com.tungnx.hobbystore.ai.retrieval.ProductLiveDataService.LiveProductData;
import com.tungnx.hobbystore.ai.vector.VectorStore;

@ExtendWith(MockitoExtension.class)
class RagRetrieverTest {

    @Mock private EmbeddingClient embeddingClient;
    @Mock private VectorStore vectorStore;
    @Mock private ProductLiveDataService liveDataService;

    private RagRetriever retriever;

    @BeforeEach
    void setUp() {
        RagProperties properties = new RagProperties();
        properties.setTopK(10);
        properties.setMaxContextChunks(5);
        properties.setMinimumScore(0.25);
        retriever = new RagRetriever(
                embeddingClient,
                vectorStore,
                new HybridReranker(),
                liveDataService,
                properties);
    }

    @Test
    void exactProductNameUsesCanonicalDatabaseMatchWithoutVectorSearch() {
        LiveProductData product = new LiveProductData(
                7L, "GUNPLA-007", "Gundam RX-78-2", new BigDecimal("950000"), 4,
                "ACTIVE", false, "gunpla", "Bandai", "Universal Century");
        when(liveDataService.findExactReference("Gundam RX-78-2"))
                .thenReturn(List.of(product));

        var context = retriever.retrieve("Gundam RX-78-2");

        assertThat(context.isEmpty()).isFalse();
        assertThat(context.text()).contains("[SP-7]", "Tồn kho hiện tại: 4");
        assertThat(context.sources()).singleElement().satisfies(source -> {
            assertThat(source.productId()).isEqualTo(7L);
            assertThat(source.url()).isEqualTo("/products/7");
        });
        verifyNoInteractions(embeddingClient, vectorStore);
    }

    @Test
    void fullCanonicalNameInQuestionFiltersOutOtherSemanticCandidates() {
        LiveProductData exactProduct = new LiveProductData(
                7L, "GUNPLA-007", "Gundam RX-78-2", new BigDecimal("950000"), 4,
                "ACTIVE", false, "gunpla", "Bandai", "Universal Century");
        var unrelated = new com.tungnx.hobbystore.ai.model.RetrievedChunk(
                "other", 8L, "Gundam Aerial", "Another Gundam", 0.95, 0.95,
                Map.of("sku", "HG-AERIAL"));
        var exact = new com.tungnx.hobbystore.ai.model.RetrievedChunk(
                "exact", 7L, "Gundam RX-78-2", "Requested product", 0.70, 0.70,
                Map.of("sku", "GUNPLA-007"));
        String query = "Gundam RX-78-2 còn hàng không?";
        when(liveDataService.findExactReference(query)).thenReturn(List.of());
        when(embeddingClient.embedQuery(query)).thenReturn(List.of(0.1, 0.2));
        when(vectorStore.search(anyList(), eq(20))).thenReturn(List.of(unrelated, exact));
        when(liveDataService.findByIds(anySet())).thenReturn(Map.of(7L, exactProduct));

        var context = retriever.retrieve(query);

        assertThat(context.sources()).singleElement()
                .satisfies(source -> assertThat(source.productId()).isEqualTo(7L));
        assertThat(context.text()).doesNotContain("Gundam Aerial");
    }

    @Test
    void vectorFailureDoesNotFallBackToLikeSearch() {
        String query = "mô hình gundam gần giống RX";
        when(liveDataService.findExactReference(query)).thenReturn(List.of());
        when(embeddingClient.embedQuery(query)).thenReturn(List.of(0.1, 0.2));
        when(vectorStore.search(anyList(), eq(20)))
                .thenThrow(new RagUnavailableException("Qdrant unavailable"));

        var context = retriever.retrieve(query);

        assertThat(context.isEmpty()).isTrue();
    }
}

package com.tungnx.hobbystore.ai.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.tungnx.hobbystore.ai.model.RetrievedChunk;

class HybridRerankerTest {

    private final HybridReranker reranker = new HybridReranker();

    @Test
    void exactSkuMatchCanPromoteRelevantProduct() {
        RetrievedChunk semanticOnly = chunk("a", "Mô hình robot", "mô hình chiến đấu", 0.80, "OTHER");
        RetrievedChunk exactSku = chunk("b", "Gundam RX", "mô hình lắp ráp", 0.65, "RX-78-2");

        var ranked = reranker.rerank("Tôi muốn tìm RX-78-2", List.of(semanticOnly, exactSku));

        assertThat(ranked.getFirst().id()).isEqualTo("b");
        assertThat(ranked.getFirst().finalScore()).isGreaterThan(ranked.getLast().finalScore());
    }

    private RetrievedChunk chunk(String id, String title, String content, double score, String sku) {
        return new RetrievedChunk(id, 1L, title, content, score, score, Map.of("sku", sku));
    }
}

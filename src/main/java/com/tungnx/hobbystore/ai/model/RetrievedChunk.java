package com.tungnx.hobbystore.ai.model;

import java.util.Map;

public record RetrievedChunk(
        String id,
        Long productId,
        String title,
        String content,
        double semanticScore,
        double finalScore,
        Map<String, Object> metadata) {

    public RetrievedChunk withFinalScore(double score) {
        return new RetrievedChunk(id, productId, title, content, semanticScore, score, metadata);
    }
}

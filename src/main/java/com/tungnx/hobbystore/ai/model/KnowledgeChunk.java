package com.tungnx.hobbystore.ai.model;

import java.util.Map;

public record KnowledgeChunk(
        String id,
        String documentId,
        Long productId,
        String title,
        String language,
        String content,
        String contentHash,
        Map<String, Object> metadata) {
}

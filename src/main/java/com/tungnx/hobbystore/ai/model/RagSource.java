package com.tungnx.hobbystore.ai.model;

public record RagSource(
        String reference,
        Long productId,
        String title,
        String url,
        double score) {
}

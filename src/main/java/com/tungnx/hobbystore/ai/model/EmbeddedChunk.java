package com.tungnx.hobbystore.ai.model;

import java.util.List;

public record EmbeddedChunk(KnowledgeChunk chunk, List<Double> vector) {
}

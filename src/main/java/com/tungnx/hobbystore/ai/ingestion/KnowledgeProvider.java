package com.tungnx.hobbystore.ai.ingestion;

import java.util.List;

import com.tungnx.hobbystore.ai.model.KnowledgeChunk;

public interface KnowledgeProvider {

    List<KnowledgeChunk> loadChunks();
}

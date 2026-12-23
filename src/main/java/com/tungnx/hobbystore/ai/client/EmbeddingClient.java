package com.tungnx.hobbystore.ai.client;

import java.util.List;

public interface EmbeddingClient {

    List<List<Double>> embedDocuments(List<String> documents);

    List<Double> embedQuery(String query);
}

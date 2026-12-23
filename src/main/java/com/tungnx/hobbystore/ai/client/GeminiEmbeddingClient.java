package com.tungnx.hobbystore.ai.client;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.tungnx.hobbystore.ai.config.RagProperties;
import com.tungnx.hobbystore.ai.exception.RagUnavailableException;

@Component
public class GeminiEmbeddingClient implements EmbeddingClient {

    private static final int BATCH_SIZE = 20;

    private final RagProperties properties;
    private final RestClient restClient;

    public GeminiEmbeddingClient(RagProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.getConnectTimeoutMilliseconds()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.getReadTimeoutMilliseconds()));
        this.restClient = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com")
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public List<List<Double>> embedDocuments(List<String> documents) {
        requireConfiguration();
        List<List<Double>> result = new ArrayList<>();
        for (int start = 0; start < documents.size(); start += BATCH_SIZE) {
            int end = Math.min(start + BATCH_SIZE, documents.size());
            result.addAll(embedBatch(documents.subList(start, end), "RETRIEVAL_DOCUMENT"));
        }
        return result;
    }

    @Override
    public List<Double> embedQuery(String query) {
        requireConfiguration();
        return embedBatch(List.of(query), "RETRIEVAL_QUERY").getFirst();
    }

    private List<List<Double>> embedBatch(List<String> texts, String taskType) {
        String modelPath = "models/" + properties.getEmbeddingModel();
        List<Map<String, Object>> requests = texts.stream()
                .map(text -> embeddingRequest(modelPath, text, taskType))
                .toList();
        try {
            JsonNode response = restClient.post()
                    .uri("/v1beta/models/{model}:batchEmbedContents", properties.getEmbeddingModel())
                    .header("x-goog-api-key", properties.getGeminiApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("requests", requests))
                    .retrieve()
                    .body(JsonNode.class);
            return parseEmbeddings(response, texts.size());
        } catch (RuntimeException ex) {
            throw new RagUnavailableException("Không thể tạo embedding từ Gemini", ex);
        }
    }

    private Map<String, Object> embeddingRequest(String model, String text, String taskType) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", model);
        request.put("content", Map.of("parts", List.of(Map.of("text", text))));
        request.put("taskType", taskType);
        request.put("outputDimensionality", properties.getEmbeddingDimensions());
        return request;
    }

    private List<List<Double>> parseEmbeddings(JsonNode response, int expectedSize) {
        JsonNode embeddings = response == null ? null : response.path("embeddings");
        if (embeddings == null || !embeddings.isArray() || embeddings.size() != expectedSize) {
            throw new RagUnavailableException("Gemini trả về số lượng embedding không hợp lệ");
        }
        List<List<Double>> result = new ArrayList<>();
        for (JsonNode embedding : embeddings) {
            JsonNode values = embedding.path("values");
            if (!values.isArray() || values.size() != properties.getEmbeddingDimensions()) {
                throw new RagUnavailableException("Embedding không đúng số chiều đã cấu hình");
            }
            List<Double> vector = new ArrayList<>(values.size());
            values.forEach(value -> vector.add(value.asDouble()));
            result.add(vector);
        }
        return result;
    }

    private void requireConfiguration() {
        if (!properties.isEnabled() || !StringUtils.hasText(properties.getGeminiApiKey())) {
            throw new RagUnavailableException("RAG chưa được bật hoặc chưa cấu hình GEMINI_API_KEY");
        }
    }
}

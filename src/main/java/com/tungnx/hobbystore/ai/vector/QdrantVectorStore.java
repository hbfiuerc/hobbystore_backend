package com.tungnx.hobbystore.ai.vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.tungnx.hobbystore.ai.config.RagProperties;
import com.tungnx.hobbystore.ai.exception.RagUnavailableException;
import com.tungnx.hobbystore.ai.model.EmbeddedChunk;
import com.tungnx.hobbystore.ai.model.KnowledgeChunk;
import com.tungnx.hobbystore.ai.model.RetrievedChunk;

@Component
public class QdrantVectorStore implements VectorStore {

    private static final int UPSERT_BATCH_SIZE = 64;

    private final RagProperties properties;
    private final RestClient restClient;

    public QdrantVectorStore(RagProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.getConnectTimeoutMilliseconds()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.getReadTimeoutMilliseconds()));
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.getQdrantUrl())
                .requestFactory(requestFactory);
        if (StringUtils.hasText(properties.getQdrantApiKey())) {
            builder.defaultHeader("api-key", properties.getQdrantApiKey());
        }
        this.restClient = builder.build();
    }

    @Override
    public void replaceAll(List<EmbeddedChunk> chunks, String indexVersion) {
        requireEnabled();
        ensureCollection();
        try {
            for (int start = 0; start < chunks.size(); start += UPSERT_BATCH_SIZE) {
                int end = Math.min(start + UPSERT_BATCH_SIZE, chunks.size());
                List<Map<String, Object>> points = chunks.subList(start, end).stream()
                        .map(item -> toPoint(item, indexVersion))
                        .toList();
                restClient.put()
                        .uri("/collections/{collection}/points?wait=true", properties.getCollectionName())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("points", points))
                        .retrieve()
                        .toBodilessEntity();
            }
            deleteOlderIndexVersions(indexVersion);
        } catch (RuntimeException ex) {
            throw new RagUnavailableException("Không thể cập nhật vector index trên Qdrant", ex);
        }
    }

    @Override
    public List<RetrievedChunk> search(List<Double> queryVector, int limit) {
        requireEnabled();
        ensureCollection();
        try {
            JsonNode response = restClient.post()
                    .uri("/collections/{collection}/points/query", properties.getCollectionName())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "query", queryVector,
                            "limit", Math.max(1, limit),
                            "with_payload", true,
                            "with_vector", false))
                    .retrieve()
                    .body(JsonNode.class);
            return parseSearchResponse(response);
        } catch (RuntimeException ex) {
            throw new RagUnavailableException("Không thể truy vấn vector index trên Qdrant", ex);
        }
    }

    @Override
    public VectorStoreStats getStats() {
        if (!properties.isEnabled()) return VectorStoreStats.unavailable();
        try {
            JsonNode response = restClient.get()
                    .uri("/collections/{collection}", properties.getCollectionName())
                    .retrieve()
                    .body(JsonNode.class);
            long pointsCount = response == null ? 0 : response.path("result").path("points_count").asLong(0);
            return new VectorStoreStats(true, pointsCount);
        } catch (HttpClientErrorException.NotFound ex) {
            // Qdrant is reachable; the collection will be created by the first re-index.
            return new VectorStoreStats(true, 0);
        } catch (RuntimeException ex) {
            return VectorStoreStats.unavailable();
        }
    }

    private void ensureCollection() {
        try {
            restClient.get()
                    .uri("/collections/{collection}", properties.getCollectionName())
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ex) {
            restClient.put()
                    .uri("/collections/{collection}", properties.getCollectionName())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("vectors", Map.of(
                            "size", properties.getEmbeddingDimensions(),
                            "distance", "Cosine")))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException ex) {
            throw new RagUnavailableException("Không thể kết nối Qdrant", ex);
        }
    }

    private Map<String, Object> toPoint(EmbeddedChunk embedded, String indexVersion) {
        KnowledgeChunk chunk = embedded.chunk();
        Map<String, Object> payload = new HashMap<>(chunk.metadata());
        payload.put("document_id", chunk.documentId());
        payload.put("product_id", chunk.productId());
        payload.put("title", chunk.title());
        payload.put("language", chunk.language());
        payload.put("content", chunk.content());
        payload.put("content_hash", chunk.contentHash());
        payload.put("index_version", indexVersion);
        return Map.of(
                "id", chunk.id(),
                "vector", embedded.vector(),
                "payload", payload);
    }

    private void deleteOlderIndexVersions(String indexVersion) {
        Map<String, Object> selector = Map.of(
                "filter", Map.of(
                        "must_not", List.of(Map.of(
                                "key", "index_version",
                                "match", Map.of("value", indexVersion)))));
        restClient.post()
                .uri("/collections/{collection}/points/delete?wait=true", properties.getCollectionName())
                .contentType(MediaType.APPLICATION_JSON)
                .body(selector)
                .retrieve()
                .toBodilessEntity();
    }

    private List<RetrievedChunk> parseSearchResponse(JsonNode response) {
        JsonNode result = response == null ? null : response.path("result");
        JsonNode points = result != null && result.has("points") ? result.path("points") : result;
        if (points == null || !points.isArray()) return List.of();

        List<RetrievedChunk> chunks = new ArrayList<>();
        for (JsonNode point : points) {
            JsonNode payload = point.path("payload");
            if (!payload.isObject()) continue;
            Map<String, Object> metadata = new HashMap<>();
            payload.fields().forEachRemaining(entry -> metadata.put(entry.getKey(), scalarValue(entry.getValue())));
            Long productId = payload.path("product_id").isNumber()
                    ? payload.path("product_id").asLong()
                    : null;
            double score = point.path("score").asDouble(0);
            chunks.add(new RetrievedChunk(
                    point.path("id").asText(),
                    productId,
                    payload.path("title").asText("Nguồn dữ liệu"),
                    payload.path("content").asText(),
                    score,
                    score,
                    metadata));
        }
        return chunks;
    }

    private Object scalarValue(JsonNode value) {
        if (value.isBoolean()) return value.asBoolean();
        if (value.isIntegralNumber()) return value.asLong();
        if (value.isFloatingPointNumber()) return value.asDouble();
        return value.asText();
    }

    private void requireEnabled() {
        if (!properties.isEnabled()) {
            throw new RagUnavailableException("RAG chưa được bật");
        }
    }
}

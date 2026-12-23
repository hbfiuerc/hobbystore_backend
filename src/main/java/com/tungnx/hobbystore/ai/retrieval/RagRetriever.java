package com.tungnx.hobbystore.ai.retrieval;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.ai.client.EmbeddingClient;
import com.tungnx.hobbystore.ai.config.RagProperties;
import com.tungnx.hobbystore.ai.exception.RagUnavailableException;
import com.tungnx.hobbystore.ai.model.RagSource;
import com.tungnx.hobbystore.ai.model.RetrievedChunk;
import com.tungnx.hobbystore.ai.model.RetrievedContext;
import com.tungnx.hobbystore.ai.retrieval.ProductLiveDataService.LiveProductData;
import com.tungnx.hobbystore.ai.vector.VectorStore;

@Service
public class RagRetriever {

    private static final Logger log = LoggerFactory.getLogger(RagRetriever.class);

    private final EmbeddingClient embeddingClient;
    private final VectorStore vectorStore;
    private final HybridReranker reranker;
    private final ProductLiveDataService liveDataService;
    private final RagProperties properties;

    public RagRetriever(
            EmbeddingClient embeddingClient,
            VectorStore vectorStore,
            HybridReranker reranker,
            ProductLiveDataService liveDataService,
            RagProperties properties) {
        this.embeddingClient = embeddingClient;
        this.vectorStore = vectorStore;
        this.reranker = reranker;
        this.liveDataService = liveDataService;
        this.properties = properties;
    }

    public RetrievedContext retrieve(String query) {
        List<LiveProductData> exactProducts = liveDataService.findExactReference(query);
        if (!exactProducts.isEmpty()) {
            return exactProductContext(exactProducts);
        }

        List<RetrievedChunk> candidates = new ArrayList<>();
        try {
            candidates.addAll(vectorStore.search(
                    embeddingClient.embedQuery(query), properties.getTopK() * 2));
        } catch (RagUnavailableException ex) {
            log.warn("Vector retrieval unavailable; exact product lookup found no match: {}", ex.getMessage());
        }

        List<RetrievedChunk> ranked = reranker.rerank(query, candidates);
        List<RetrievedChunk> exactReferences = ranked.stream()
                .filter(chunk -> containsCanonicalReference(query, chunk.title())
                        || containsCanonicalReference(query, String.valueOf(chunk.metadata().getOrDefault("sku", ""))))
                .toList();
        if (!exactReferences.isEmpty()) {
            ranked = exactReferences;
        }

        Map<Long, RetrievedChunk> bestByProduct = new LinkedHashMap<>();
        for (RetrievedChunk chunk : ranked) {
            if (chunk.productId() == null || chunk.finalScore() < properties.getMinimumScore()) continue;
            bestByProduct.putIfAbsent(chunk.productId(), chunk);
            if (bestByProduct.size() >= properties.getMaxContextChunks()) break;
        }

        Map<Long, LiveProductData> liveData = liveDataService.findByIds(bestByProduct.keySet());
        StringBuilder context = new StringBuilder();
        List<RagSource> sources = new ArrayList<>();
        for (Map.Entry<Long, RetrievedChunk> entry : bestByProduct.entrySet()) {
            LiveProductData product = liveData.get(entry.getKey());
            if (product == null) continue;
            RetrievedChunk chunk = entry.getValue();
            String reference = "SP-" + product.id();
            context.append("[").append(reference).append("]\n")
                    .append(product.asContext()).append("\n")
                    .append("Thông tin mô tả: ").append(chunk.content()).append("\n\n");
            sources.add(new RagSource(
                    reference,
                    product.id(),
                    product.name(),
                    "/products/" + product.id(),
                    chunk.finalScore()));
        }
        return new RetrievedContext(context.toString().trim(), sources);
    }

    private RetrievedContext exactProductContext(List<LiveProductData> products) {
        StringBuilder context = new StringBuilder();
        List<RagSource> sources = new ArrayList<>();
        for (LiveProductData product : products) {
            String reference = "SP-" + product.id();
            context.append("[").append(reference).append("]\n")
                    .append(product.asContext()).append("\n\n");
            sources.add(new RagSource(
                    reference,
                    product.id(),
                    product.name(),
                    "/products/" + product.id(),
                    1.0));
        }
        return new RetrievedContext(context.toString().trim(), sources);
    }

    private boolean containsCanonicalReference(String query, String reference) {
        String normalizedQuery = normalizeReference(query);
        String normalizedReference = normalizeReference(reference);
        if (normalizedReference.isBlank()) return false;
        return Pattern.compile("(^| )" + Pattern.quote(normalizedReference) + "($| )")
                .matcher(normalizedQuery)
                .find();
    }

    private String normalizeReference(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replace('đ', 'd')
                .replaceAll("[^a-z0-9]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }
}

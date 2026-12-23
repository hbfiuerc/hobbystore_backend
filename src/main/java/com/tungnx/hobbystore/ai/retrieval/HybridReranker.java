package com.tungnx.hobbystore.ai.retrieval;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.tungnx.hobbystore.ai.model.RetrievedChunk;

@Component
public class HybridReranker {

    private static final Set<String> STOP_WORDS = Set.of(
            "la", "va", "co", "cho", "cua", "toi", "minh", "ban", "mot", "nhung", "san", "pham");

    public List<RetrievedChunk> rerank(String query, List<RetrievedChunk> candidates) {
        Set<String> queryTerms = terms(query);
        return candidates.stream()
                .map(candidate -> candidate.withFinalScore(combinedScore(queryTerms, candidate)))
                .sorted((left, right) -> Double.compare(right.finalScore(), left.finalScore()))
                .toList();
    }

    private double combinedScore(Set<String> queryTerms, RetrievedChunk candidate) {
        Set<String> candidateTerms = terms(candidate.title() + " " + candidate.content() + " " +
                candidate.metadata().getOrDefault("sku", ""));
        long matches = queryTerms.stream().filter(candidateTerms::contains).count();
        double lexicalScore = queryTerms.isEmpty() ? 0 : (double) matches / queryTerms.size();
        String normalizedQuery = normalize(String.join(" ", queryTerms));
        String sku = normalize(String.valueOf(candidate.metadata().getOrDefault("sku", "")));
        if (!sku.isBlank() && normalizedQuery.contains(sku)) lexicalScore = 1.0;
        return (candidate.semanticScore() * 0.75) + (lexicalScore * 0.25);
    }

    private Set<String> terms(String value) {
        Set<String> result = new HashSet<>();
        Arrays.stream(normalize(value).split("[^a-z0-9]+"))
                .filter(term -> term.length() > 1 && !STOP_WORDS.contains(term))
                .forEach(result::add);
        return result;
    }

    private String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replace('đ', 'd');
    }
}

package com.tungnx.hobbystore.ai.evaluation.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RagEvaluationMetrics {

    private static final Pattern PRODUCT_CITATION = Pattern.compile("\\[SP-(\\d+)]", Pattern.CASE_INSENSITIVE);

    private RagEvaluationMetrics() {
    }

    public static DeterministicScores calculate(
            Set<Long> expectedProductIds,
            List<Long> retrievedProductIds,
            String answer) {
        Set<Long> expected = expectedProductIds == null ? Set.of() : new HashSet<>(expectedProductIds);
        List<Long> retrieved = retrievedProductIds == null ? List.of() : retrievedProductIds;
        Set<Long> citations = extractCitations(answer);

        Double recall = null;
        Double reciprocalRank = null;
        Double citationCoverage = null;
        if (!expected.isEmpty()) {
            long retrievedExpected = expected.stream().filter(retrieved::contains).count();
            recall = (double) retrievedExpected / expected.size();
            reciprocalRank = 0.0;
            for (int index = 0; index < retrieved.size(); index++) {
                if (expected.contains(retrieved.get(index))) {
                    reciprocalRank = 1.0 / (index + 1);
                    break;
                }
            }
            citationCoverage = (double) expected.stream().filter(citations::contains).count() / expected.size();
        }

        Set<Long> retrievedSet = new HashSet<>(retrieved);
        double citationPrecision = citations.isEmpty()
                ? 0.0
                : (double) citations.stream().filter(retrievedSet::contains).count() / citations.size();
        return new DeterministicScores(recall, reciprocalRank, citationPrecision, citationCoverage, citations);
    }

    public static double overall(DeterministicScores deterministic, RagEvaluationJudge.JudgeScore judge) {
        List<Double> values = new ArrayList<>();
        add(values, deterministic.recallAtK());
        add(values, deterministic.reciprocalRank());
        add(values, deterministic.citationPrecision());
        add(values, deterministic.citationCoverage());
        if (judge != null) {
            add(values, judge.faithfulness());
            add(values, judge.answerRelevance());
            add(values, judge.completeness());
        }
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    private static Set<Long> extractCitations(String answer) {
        Set<Long> citations = new LinkedHashSet<>();
        Matcher matcher = PRODUCT_CITATION.matcher(answer == null ? "" : answer);
        while (matcher.find()) citations.add(Long.valueOf(matcher.group(1)));
        return citations;
    }

    private static void add(List<Double> values, Double value) {
        if (value != null && Double.isFinite(value)) values.add(value);
    }

    public record DeterministicScores(
            Double recallAtK,
            Double reciprocalRank,
            double citationPrecision,
            Double citationCoverage,
            Set<Long> citations) {
    }
}

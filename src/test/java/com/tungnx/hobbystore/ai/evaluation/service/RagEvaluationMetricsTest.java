package com.tungnx.hobbystore.ai.evaluation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.tungnx.hobbystore.ai.evaluation.service.RagEvaluationJudge.JudgeScore;

class RagEvaluationMetricsTest {

    @Test
    void calculatesRetrievalRankingAndCitationScores() {
        var scores = RagEvaluationMetrics.calculate(
                Set.of(10L, 20L),
                List.of(30L, 10L, 40L),
                "Sản phẩm phù hợp là [SP-10], không phải [SP-999].");

        assertThat(scores.recallAtK()).isEqualTo(0.5);
        assertThat(scores.reciprocalRank()).isEqualTo(0.5);
        assertThat(scores.citationPrecision()).isEqualTo(0.5);
        assertThat(scores.citationCoverage()).isEqualTo(0.5);
        assertThat(scores.citations()).containsExactly(10L, 999L);
    }

    @Test
    void overallUsesOnlyMetricsThatCanBeMeasured() {
        var deterministic = RagEvaluationMetrics.calculate(
                Set.of(10L), List.of(10L), "Còn hàng [SP-10].");
        var judge = new JudgeScore(0.8, 0.9, 0.7, "Tốt");

        double overall = RagEvaluationMetrics.overall(deterministic, judge);

        assertThat(overall).isCloseTo(0.914285, org.assertj.core.data.Offset.offset(0.00001));
    }

    @Test
    void missingCitationIsMeasuredAsZero() {
        var scores = RagEvaluationMetrics.calculate(Set.of(10L), List.of(10L), "Sản phẩm còn hàng.");

        assertThat(scores.citationPrecision()).isZero();
        assertThat(scores.citationCoverage()).isZero();
    }
}

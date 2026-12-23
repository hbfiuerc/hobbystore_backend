package com.tungnx.hobbystore.ai.evaluation.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class RagEvaluationDtos {

    private RagEvaluationDtos() {
    }

    public record CaseRequest(
            @NotBlank @Size(max = 150) String name,
            @NotBlank @Size(max = 3000) String question,
            @NotBlank @Size(max = 5000) String expectedAnswer,
            Set<Long> expectedProductIds,
            @Size(max = 300) String tags,
            Boolean expectedGrounded,
            Boolean enabled) {
    }

    public record CaseResponse(
            Long id,
            String name,
            String question,
            String expectedAnswer,
            Set<Long> expectedProductIds,
            String tags,
            boolean expectedGrounded,
            boolean enabled,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
    }

    public record StartRunRequest(List<Long> caseIds) {
    }

    public record StartRunResponse(Long runId, int totalCases, String state) {
    }

    public record RunSummary(
            Long id,
            String state,
            LocalDateTime startedAt,
            LocalDateTime finishedAt,
            int totalCases,
            int completedCases,
            int passedCases,
            Double passRate,
            Double retrievalHitRate,
            Double meanRecallAtK,
            Double meanReciprocalRank,
            Double meanCitationPrecision,
            Double meanFaithfulness,
            Double meanAnswerRelevance,
            Double meanOverallScore,
            double passThreshold,
            String configurationSnapshot,
            String error) {
    }

    public record ResultResponse(
            Long id,
            Long caseId,
            String caseName,
            String question,
            String expectedAnswer,
            String generatedAnswer,
            List<Long> expectedProductIds,
            List<Long> retrievedProductIds,
            Double recallAtK,
            Double reciprocalRank,
            Double citationPrecision,
            Double citationCoverage,
            Double faithfulness,
            Double answerRelevance,
            Double completeness,
            double overallScore,
            boolean passed,
            boolean grounded,
            boolean expectedGrounded,
            boolean groundednessMatch,
            long latencyMilliseconds,
            String judgeExplanation,
            String error) {
    }

    public record RunDetail(RunSummary run, List<ResultResponse> results) {
    }
}

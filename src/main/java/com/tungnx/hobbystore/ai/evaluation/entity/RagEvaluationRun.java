package com.tungnx.hobbystore.ai.evaluation.entity;

import java.time.LocalDateTime;

import com.tungnx.hobbystore.ai.evaluation.model.RagEvaluationRunState;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "rag_evaluation_runs")
public class RagEvaluationRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RagEvaluationRunState state;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Column(name = "total_cases", nullable = false)
    private int totalCases;

    @Column(name = "completed_cases", nullable = false)
    private int completedCases;

    @Column(name = "passed_cases", nullable = false)
    private int passedCases;

    @Column(name = "retrieval_hit_rate")
    private Double retrievalHitRate;

    @Column(name = "mean_recall_at_k")
    private Double meanRecallAtK;

    @Column(name = "mean_reciprocal_rank")
    private Double meanReciprocalRank;

    @Column(name = "mean_citation_precision")
    private Double meanCitationPrecision;

    @Column(name = "mean_faithfulness")
    private Double meanFaithfulness;

    @Column(name = "mean_answer_relevance")
    private Double meanAnswerRelevance;

    @Column(name = "mean_overall_score")
    private Double meanOverallScore;

    @Column(name = "pass_threshold", nullable = false)
    private double passThreshold;

    @Column(name = "configuration_snapshot", columnDefinition = "TEXT")
    private String configurationSnapshot;

    @Column(columnDefinition = "TEXT")
    private String error;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public RagEvaluationRunState getState() { return state; }
    public void setState(RagEvaluationRunState state) { this.state = state; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getFinishedAt() { return finishedAt; }
    public void setFinishedAt(LocalDateTime finishedAt) { this.finishedAt = finishedAt; }
    public int getTotalCases() { return totalCases; }
    public void setTotalCases(int totalCases) { this.totalCases = totalCases; }
    public int getCompletedCases() { return completedCases; }
    public void setCompletedCases(int completedCases) { this.completedCases = completedCases; }
    public int getPassedCases() { return passedCases; }
    public void setPassedCases(int passedCases) { this.passedCases = passedCases; }
    public Double getRetrievalHitRate() { return retrievalHitRate; }
    public void setRetrievalHitRate(Double value) { this.retrievalHitRate = value; }
    public Double getMeanRecallAtK() { return meanRecallAtK; }
    public void setMeanRecallAtK(Double value) { this.meanRecallAtK = value; }
    public Double getMeanReciprocalRank() { return meanReciprocalRank; }
    public void setMeanReciprocalRank(Double value) { this.meanReciprocalRank = value; }
    public Double getMeanCitationPrecision() { return meanCitationPrecision; }
    public void setMeanCitationPrecision(Double value) { this.meanCitationPrecision = value; }
    public Double getMeanFaithfulness() { return meanFaithfulness; }
    public void setMeanFaithfulness(Double value) { this.meanFaithfulness = value; }
    public Double getMeanAnswerRelevance() { return meanAnswerRelevance; }
    public void setMeanAnswerRelevance(Double value) { this.meanAnswerRelevance = value; }
    public Double getMeanOverallScore() { return meanOverallScore; }
    public void setMeanOverallScore(Double value) { this.meanOverallScore = value; }
    public double getPassThreshold() { return passThreshold; }
    public void setPassThreshold(double passThreshold) { this.passThreshold = passThreshold; }
    public String getConfigurationSnapshot() { return configurationSnapshot; }
    public void setConfigurationSnapshot(String value) { this.configurationSnapshot = value; }
    public String getError() { return error; }
    public void setError(String error) { this.error = error; }
}

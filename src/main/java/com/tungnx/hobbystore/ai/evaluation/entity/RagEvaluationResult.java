package com.tungnx.hobbystore.ai.evaluation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "rag_evaluation_results")
public class RagEvaluationResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private RagEvaluationRun run;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private RagEvaluationCase evaluationCase;

    @Column(name = "case_name", nullable = false, length = 150)
    private String caseName;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String question;

    @Column(name = "expected_answer", nullable = false, columnDefinition = "TEXT")
    private String expectedAnswer;

    @Column(name = "generated_answer", columnDefinition = "TEXT")
    private String generatedAnswer;

    @Column(name = "expected_product_ids", length = 1000)
    private String expectedProductIds;

    @Column(name = "retrieved_product_ids", length = 1000)
    private String retrievedProductIds;

    @Column(name = "recall_at_k")
    private Double recallAtK;

    @Column(name = "reciprocal_rank")
    private Double reciprocalRank;

    @Column(name = "citation_precision")
    private Double citationPrecision;

    @Column(name = "citation_coverage")
    private Double citationCoverage;

    private Double faithfulness;

    @Column(name = "answer_relevance")
    private Double answerRelevance;

    private Double completeness;

    @Column(name = "overall_score", nullable = false)
    private double overallScore;

    @Column(nullable = false)
    private boolean passed;

    @Column(nullable = false)
    private boolean grounded;

    @Column(name = "expected_grounded", nullable = false)
    private boolean expectedGrounded;

    @Column(name = "groundedness_match", nullable = false)
    private boolean groundednessMatch;

    @Column(name = "latency_milliseconds", nullable = false)
    private long latencyMilliseconds;

    @Column(name = "judge_explanation", columnDefinition = "TEXT")
    private String judgeExplanation;

    @Column(columnDefinition = "TEXT")
    private String error;

    public Long getId() { return id; }
    public RagEvaluationRun getRun() { return run; }
    public void setRun(RagEvaluationRun run) { this.run = run; }
    public RagEvaluationCase getEvaluationCase() { return evaluationCase; }
    public void setEvaluationCase(RagEvaluationCase value) { this.evaluationCase = value; }
    public String getCaseName() { return caseName; }
    public void setCaseName(String value) { this.caseName = value; }
    public String getQuestion() { return question; }
    public void setQuestion(String value) { this.question = value; }
    public String getExpectedAnswer() { return expectedAnswer; }
    public void setExpectedAnswer(String value) { this.expectedAnswer = value; }
    public String getGeneratedAnswer() { return generatedAnswer; }
    public void setGeneratedAnswer(String value) { this.generatedAnswer = value; }
    public String getExpectedProductIds() { return expectedProductIds; }
    public void setExpectedProductIds(String value) { this.expectedProductIds = value; }
    public String getRetrievedProductIds() { return retrievedProductIds; }
    public void setRetrievedProductIds(String value) { this.retrievedProductIds = value; }
    public Double getRecallAtK() { return recallAtK; }
    public void setRecallAtK(Double value) { this.recallAtK = value; }
    public Double getReciprocalRank() { return reciprocalRank; }
    public void setReciprocalRank(Double value) { this.reciprocalRank = value; }
    public Double getCitationPrecision() { return citationPrecision; }
    public void setCitationPrecision(Double value) { this.citationPrecision = value; }
    public Double getCitationCoverage() { return citationCoverage; }
    public void setCitationCoverage(Double value) { this.citationCoverage = value; }
    public Double getFaithfulness() { return faithfulness; }
    public void setFaithfulness(Double value) { this.faithfulness = value; }
    public Double getAnswerRelevance() { return answerRelevance; }
    public void setAnswerRelevance(Double value) { this.answerRelevance = value; }
    public Double getCompleteness() { return completeness; }
    public void setCompleteness(Double value) { this.completeness = value; }
    public double getOverallScore() { return overallScore; }
    public void setOverallScore(double value) { this.overallScore = value; }
    public boolean isPassed() { return passed; }
    public void setPassed(boolean passed) { this.passed = passed; }
    public boolean isGrounded() { return grounded; }
    public void setGrounded(boolean grounded) { this.grounded = grounded; }
    public boolean isExpectedGrounded() { return expectedGrounded; }
    public void setExpectedGrounded(boolean value) { this.expectedGrounded = value; }
    public boolean isGroundednessMatch() { return groundednessMatch; }
    public void setGroundednessMatch(boolean value) { this.groundednessMatch = value; }
    public long getLatencyMilliseconds() { return latencyMilliseconds; }
    public void setLatencyMilliseconds(long value) { this.latencyMilliseconds = value; }
    public String getJudgeExplanation() { return judgeExplanation; }
    public void setJudgeExplanation(String value) { this.judgeExplanation = value; }
    public String getError() { return error; }
    public void setError(String error) { this.error = error; }
}

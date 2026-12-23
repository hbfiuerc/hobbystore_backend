package com.tungnx.hobbystore.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

@ConfigurationProperties(prefix = "app.rag")
@Validated
public class RagProperties {

    private boolean enabled;
    private String geminiApiKey = "";
    @NotBlank
    private String chatModel = "gemini-2.5-flash";
    @NotBlank
    private String embeddingModel = "gemini-embedding-001";
    @Min(1)
    private int embeddingDimensions = 768;
    @NotBlank
    private String qdrantUrl = "http://localhost:6333";
    private String qdrantApiKey = "";
    @NotBlank
    private String collectionName = "hobbystore_knowledge";
    @Min(1)
    private int topK = 12;
    @Min(1)
    private int maxContextChunks = 6;
    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private double minimumScore = 0.25;
    @Min(0)
    private int maxHistoryMessages = 8;
    @Min(100)
    private int connectTimeoutMilliseconds = 5_000;
    @Min(100)
    private int readTimeoutMilliseconds = 30_000;
    @Min(1)
    private int evaluationMaxCasesPerRun = 50;
    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private double evaluationPassThreshold = 0.7;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getGeminiApiKey() { return geminiApiKey; }
    public void setGeminiApiKey(String geminiApiKey) { this.geminiApiKey = geminiApiKey; }
    public String getChatModel() { return chatModel; }
    public void setChatModel(String chatModel) { this.chatModel = chatModel; }
    public String getEmbeddingModel() { return embeddingModel; }
    public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }
    public int getEmbeddingDimensions() { return embeddingDimensions; }
    public void setEmbeddingDimensions(int embeddingDimensions) { this.embeddingDimensions = embeddingDimensions; }
    public String getQdrantUrl() { return qdrantUrl; }
    public void setQdrantUrl(String qdrantUrl) { this.qdrantUrl = qdrantUrl; }
    public String getQdrantApiKey() { return qdrantApiKey; }
    public void setQdrantApiKey(String qdrantApiKey) { this.qdrantApiKey = qdrantApiKey; }
    public String getCollectionName() { return collectionName; }
    public void setCollectionName(String collectionName) { this.collectionName = collectionName; }
    public int getTopK() { return topK; }
    public void setTopK(int topK) { this.topK = topK; }
    public int getMaxContextChunks() { return maxContextChunks; }
    public void setMaxContextChunks(int maxContextChunks) { this.maxContextChunks = maxContextChunks; }
    public double getMinimumScore() { return minimumScore; }
    public void setMinimumScore(double minimumScore) { this.minimumScore = minimumScore; }
    public int getMaxHistoryMessages() { return maxHistoryMessages; }
    public void setMaxHistoryMessages(int maxHistoryMessages) { this.maxHistoryMessages = maxHistoryMessages; }
    public int getConnectTimeoutMilliseconds() { return connectTimeoutMilliseconds; }
    public void setConnectTimeoutMilliseconds(int value) { this.connectTimeoutMilliseconds = value; }
    public int getReadTimeoutMilliseconds() { return readTimeoutMilliseconds; }
    public void setReadTimeoutMilliseconds(int value) { this.readTimeoutMilliseconds = value; }
    public int getEvaluationMaxCasesPerRun() { return evaluationMaxCasesPerRun; }
    public void setEvaluationMaxCasesPerRun(int value) { this.evaluationMaxCasesPerRun = value; }
    public double getEvaluationPassThreshold() { return evaluationPassThreshold; }
    public void setEvaluationPassThreshold(double value) { this.evaluationPassThreshold = value; }
}

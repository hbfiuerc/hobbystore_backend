package com.tungnx.hobbystore.ai.evaluation.entity;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "rag_evaluation_cases", uniqueConstraints =
        @UniqueConstraint(name = "uk_rag_evaluation_case_name", columnNames = "name"))
public class RagEvaluationCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String question;

    @Column(name = "expected_answer", nullable = false, columnDefinition = "TEXT")
    private String expectedAnswer;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "rag_evaluation_case_products",
            joinColumns = @JoinColumn(name = "case_id"))
    @Column(name = "product_id", nullable = false)
    private Set<Long> expectedProductIds = new LinkedHashSet<>();

    @Column(length = 300)
    private String tags;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "expected_grounded", nullable = false)
    private boolean expectedGrounded = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }
    public String getExpectedAnswer() { return expectedAnswer; }
    public void setExpectedAnswer(String expectedAnswer) { this.expectedAnswer = expectedAnswer; }
    public Set<Long> getExpectedProductIds() { return expectedProductIds; }
    public void setExpectedProductIds(Set<Long> expectedProductIds) {
        this.expectedProductIds = expectedProductIds == null
                ? new LinkedHashSet<>()
                : new LinkedHashSet<>(expectedProductIds);
    }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isExpectedGrounded() { return expectedGrounded; }
    public void setExpectedGrounded(boolean value) { this.expectedGrounded = value; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}

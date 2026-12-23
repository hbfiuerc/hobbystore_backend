package com.tungnx.hobbystore.ai.evaluation.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tungnx.hobbystore.ai.evaluation.entity.RagEvaluationResult;

public interface RagEvaluationResultRepository extends JpaRepository<RagEvaluationResult, Long> {
    List<RagEvaluationResult> findByRunIdOrderByIdAsc(Long runId);
}

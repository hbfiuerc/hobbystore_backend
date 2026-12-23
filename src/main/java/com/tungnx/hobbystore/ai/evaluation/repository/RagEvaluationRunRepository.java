package com.tungnx.hobbystore.ai.evaluation.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.tungnx.hobbystore.ai.evaluation.entity.RagEvaluationRun;

public interface RagEvaluationRunRepository extends JpaRepository<RagEvaluationRun, Long> {
    Optional<RagEvaluationRun> findFirstByOrderByStartedAtDesc();
    List<RagEvaluationRun> findAllByOrderByStartedAtDesc(Pageable pageable);
}

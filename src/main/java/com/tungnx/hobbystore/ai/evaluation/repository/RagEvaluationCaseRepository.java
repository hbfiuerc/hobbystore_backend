package com.tungnx.hobbystore.ai.evaluation.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tungnx.hobbystore.ai.evaluation.entity.RagEvaluationCase;

public interface RagEvaluationCaseRepository extends JpaRepository<RagEvaluationCase, Long> {
    List<RagEvaluationCase> findAllByOrderByUpdatedAtDesc();
    List<RagEvaluationCase> findByEnabledTrueOrderByIdAsc();
    List<RagEvaluationCase> findByIdInAndEnabledTrueOrderByIdAsc(Collection<Long> ids);
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
    boolean existsByNameIgnoreCase(String name);
}

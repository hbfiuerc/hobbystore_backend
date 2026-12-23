package com.tungnx.hobbystore.ai.evaluation.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.ai.evaluation.dto.RagEvaluationDtos.CaseRequest;
import com.tungnx.hobbystore.ai.evaluation.dto.RagEvaluationDtos.CaseResponse;
import com.tungnx.hobbystore.ai.evaluation.entity.RagEvaluationCase;
import com.tungnx.hobbystore.ai.evaluation.repository.RagEvaluationCaseRepository;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.ProductRepository;

@Service
public class RagEvaluationCaseService {

    private final RagEvaluationCaseRepository caseRepository;
    private final ProductRepository productRepository;

    public RagEvaluationCaseService(
            RagEvaluationCaseRepository caseRepository,
            ProductRepository productRepository) {
        this.caseRepository = caseRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<CaseResponse> getCases() {
        return caseRepository.findAllByOrderByUpdatedAtDesc().stream().map(this::toResponse).toList();
    }

    @Transactional
    public CaseResponse create(CaseRequest request) {
        String name = normalize(request.name());
        if (caseRepository.existsByNameIgnoreCase(name)) {
            throw new BadRequestException("Tên bộ kiểm thử đã tồn tại");
        }
        RagEvaluationCase evaluationCase = new RagEvaluationCase();
        apply(evaluationCase, request, name);
        return toResponse(caseRepository.save(evaluationCase));
    }

    @Transactional
    public CaseResponse update(Long id, CaseRequest request) {
        RagEvaluationCase evaluationCase = caseRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy test case RAG"));
        String name = normalize(request.name());
        if (caseRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BadRequestException("Tên bộ kiểm thử đã tồn tại");
        }
        apply(evaluationCase, request, name);
        return toResponse(evaluationCase);
    }

    private void apply(RagEvaluationCase target, CaseRequest request, String name) {
        Set<Long> productIds = request.expectedProductIds() == null
                ? Set.of()
                : request.expectedProductIds().stream()
                        .filter(id -> id != null && id > 0)
                        .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        if (!productIds.isEmpty() && productRepository.findAllById(productIds).size() != productIds.size()) {
            throw new BadRequestException("Có sản phẩm kỳ vọng không tồn tại");
        }
        target.setName(name);
        target.setQuestion(normalize(request.question()));
        target.setExpectedAnswer(normalize(request.expectedAnswer()));
        target.setExpectedProductIds(productIds);
        target.setTags(normalizeNullable(request.tags()));
        target.setExpectedGrounded(request.expectedGrounded() == null || request.expectedGrounded());
        target.setEnabled(request.enabled() == null || request.enabled());
    }

    private CaseResponse toResponse(RagEvaluationCase value) {
        return new CaseResponse(
                value.getId(), value.getName(), value.getQuestion(), value.getExpectedAnswer(),
                Set.copyOf(value.getExpectedProductIds()), value.getTags(), value.isExpectedGrounded(), value.isEnabled(),
                value.getCreatedAt(), value.getUpdatedAt());
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizeNullable(String value) {
        String normalized = normalize(value);
        return normalized.isEmpty() ? null : normalized;
    }
}

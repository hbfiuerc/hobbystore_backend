package com.tungnx.hobbystore.ai.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.ai.evaluation.dto.RagEvaluationDtos.CaseRequest;
import com.tungnx.hobbystore.ai.evaluation.dto.RagEvaluationDtos.StartRunRequest;
import com.tungnx.hobbystore.ai.evaluation.service.RagEvaluationCaseService;
import com.tungnx.hobbystore.ai.evaluation.service.RagEvaluationRunService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/rag/evaluation")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class RagEvaluationAdminController {

    private final RagEvaluationCaseService caseService;
    private final RagEvaluationRunService runService;

    public RagEvaluationAdminController(
            RagEvaluationCaseService caseService,
            RagEvaluationRunService runService) {
        this.caseService = caseService;
        this.runService = runService;
    }

    @GetMapping("/cases")
    public ResponseEntity<?> getCases() {
        return ResponseEntity.ok(caseService.getCases());
    }

    @PostMapping("/cases")
    public ResponseEntity<?> createCase(@Valid @RequestBody CaseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(caseService.create(request));
    }

    @PutMapping("/cases/{id}")
    public ResponseEntity<?> updateCase(
            @PathVariable Long id,
            @Valid @RequestBody CaseRequest request) {
        return ResponseEntity.ok(caseService.update(id, request));
    }

    @PostMapping("/runs")
    public ResponseEntity<?> startRun(@RequestBody(required = false) StartRunRequest request) {
        return runService.start(request)
                .<ResponseEntity<?>>map(value -> ResponseEntity.accepted().body(value))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                        "message", "RAG chưa được bật hoặc một lần đánh giá đang chạy")));
    }

    @GetMapping("/runs/latest")
    public ResponseEntity<?> latestRun() {
        return runService.latest()
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/runs")
    public ResponseEntity<?> recentRuns(@RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(runService.recent(limit));
    }

    @GetMapping("/runs/{id}")
    public ResponseEntity<?> runDetail(@PathVariable Long id) {
        return ResponseEntity.ok(runService.detail(id));
    }
}

package com.tungnx.hobbystore.ai.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.ai.ingestion.RagIndexJobService;

@RestController
@RequestMapping("/api/admin/rag")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class RagAdminController {

    private final RagIndexJobService indexJobService;

    public RagAdminController(RagIndexJobService indexJobService) {
        this.indexJobService = indexJobService;
    }

    @PostMapping("/reindex")
    public ResponseEntity<?> startReindex() {
        if (!indexJobService.startFullReindex()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "RAG chưa được bật hoặc một tác vụ re-index đang chạy"));
        }
        return ResponseEntity.accepted().body(Map.of("message", "Đã bắt đầu re-index dữ liệu RAG"));
    }

    @GetMapping("/status")
    public ResponseEntity<?> getStatus() {
        return ResponseEntity.ok(indexJobService.getStatus());
    }
}

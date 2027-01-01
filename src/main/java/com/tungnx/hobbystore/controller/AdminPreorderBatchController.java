package com.tungnx.hobbystore.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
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

import com.tungnx.hobbystore.service.PreorderBatchService;
import com.tungnx.hobbystore.service.PreorderBatchService.BatchData;
import com.tungnx.hobbystore.service.PreorderBatchService.BatchDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/admin/preorder-batches")
@PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_STAFF')")
public class AdminPreorderBatchController {
    private final PreorderBatchService service;

    public AdminPreorderBatchController(PreorderBatchService service) {
        this.service = service;
    }

    @GetMapping
    public PagedModel<BatchDetails> list(@RequestParam(defaultValue = "") String sku,
            @RequestParam(defaultValue = "0") int page) {
        return new PagedModel<>(service.list(sku, PageRequest.of(Math.max(page, 0), 15,
                Sort.by(Sort.Direction.DESC, "id"))));
    }

    @GetMapping("/products/{id}")
    public List<BatchDetails> listForProduct(@PathVariable Long id) {
        return service.listForProduct(id);
    }

    @PostMapping
    public ResponseEntity<BatchDetails> create(@RequestParam String sku, @Valid @RequestBody BatchRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(sku, request.toData()));
    }

    @PutMapping("/{id}")
    public BatchDetails update(@PathVariable Long id, @Valid @RequestBody BatchRequest request) {
        return service.update(id, request.toData());
    }

    public record BatchRequest(@NotBlank @Size(max = 60) String code, @NotNull LocalDate expectedOn,
            @PastOrPresent LocalDate arrivedOn, @NotNull @Positive Integer quantity) {
        BatchData toData() {
            return new BatchData(code, expectedOn, arrivedOn, quantity);
        }
    }
}

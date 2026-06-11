package com.monoflexia.dynamic.infrastructure.web;

import com.monoflexia.dynamic.application.RecordService;
import com.monoflexia.dynamic.application.dto.CreateRecordRequest;
import com.monoflexia.dynamic.application.dto.DynamicRecordResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/dynamic/records")
@RequiredArgsConstructor
@Tag(name = "Records", description = "Manage dynamic records")
@SecurityRequirement(name = "bearerAuth")
public class DynamicRecordController {

    private final RecordService recordService;

    @PostMapping("/{entityId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new record for an entity", description = "Requires ADMIN role")
    public DynamicRecordResponse createRecord(
            @PathVariable UUID entityId,
            @Valid @RequestBody CreateRecordRequest request) {
        return recordService.createRecord(entityId, request);
    }

    /**
     * Lists records with pagination. Default page size: 20. Max: 100.
     * Use query params {@code ?page=0&size=20&sort=createdAt,desc}.
     */
    @GetMapping("/{entityId}")
    @Operation(summary = "List records for an entity (paginated)",
               description = "Supports ?page, ?size (max 100), ?sort query parameters")
    public Page<DynamicRecordResponse> listByEntity(
            @PathVariable UUID entityId,
            @Parameter(hidden = true)
            @PageableDefault(size = 20) Pageable pageable) {
        // Guard: cap page size to prevent unbounded queries (A6)
        Pageable bounded = capPageSize(pageable, 100);
        return recordService.listByEntity(entityId, bounded);
    }

    @GetMapping("/{entityId}/{id}")
    @Operation(summary = "Get a specific record by ID")
    public DynamicRecordResponse getById(
            @PathVariable UUID entityId,
            @PathVariable UUID id) {
        return recordService.getById(entityId, id);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Pageable capPageSize(Pageable pageable, int maxSize) {
        if (pageable.getPageSize() <= maxSize) return pageable;
        return org.springframework.data.domain.PageRequest.of(
                pageable.getPageNumber(), maxSize, pageable.getSort());
    }
}

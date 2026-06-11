package com.monoflexia.dynamic.infrastructure.web;

import com.monoflexia.dynamic.application.EntityService;
import com.monoflexia.dynamic.application.dto.AttributeDefinitionResponse;
import com.monoflexia.dynamic.application.dto.CreateAttributeRequest;
import com.monoflexia.dynamic.application.dto.CreateEntityRequest;
import com.monoflexia.dynamic.application.dto.EntityDefinitionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/dynamic/entities")
@RequiredArgsConstructor
@Tag(name = "Entities", description = "Manage dynamic entity definitions")
@SecurityRequirement(name = "bearerAuth")
public class EntityDefinitionController {

    private final EntityService entityService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new entity definition", description = "Requires ADMIN role")
    public EntityDefinitionResponse createEntity(@Valid @RequestBody CreateEntityRequest request) {
        return entityService.createEntity(request);
    }

    @GetMapping
    @Operation(summary = "List all entity definitions")
    public List<EntityDefinitionResponse> getAll() {
        return entityService.getAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get entity definition by ID")
    public EntityDefinitionResponse getById(@PathVariable UUID id) {
        return entityService.getById(id);
    }

    @PostMapping("/{id}/attributes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add attribute to entity definition", description = "Requires ADMIN role")
    public AttributeDefinitionResponse addAttribute(
            @PathVariable UUID id,
            @Valid @RequestBody CreateAttributeRequest request) {
        return entityService.addAttribute(id, request);
    }
}

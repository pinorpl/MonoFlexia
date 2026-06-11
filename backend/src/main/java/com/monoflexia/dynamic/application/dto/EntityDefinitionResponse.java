package com.monoflexia.dynamic.application.dto;

import com.monoflexia.dynamic.domain.EntityDefinition;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record EntityDefinitionResponse(
        UUID id,
        String name,
        String description,
        List<AttributeDefinitionResponse> attributes,
        LocalDateTime createdAt
) {
    public static EntityDefinitionResponse from(EntityDefinition entity) {
        List<AttributeDefinitionResponse> attrs = entity.getAttributes() == null
                ? List.of()
                : entity.getAttributes().stream()
                        .map(AttributeDefinitionResponse::from)
                        .toList();

        return new EntityDefinitionResponse(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                attrs,
                entity.getCreatedAt()
        );
    }
}

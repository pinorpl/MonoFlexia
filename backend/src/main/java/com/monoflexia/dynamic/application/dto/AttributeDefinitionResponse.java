package com.monoflexia.dynamic.application.dto;

import com.monoflexia.dynamic.domain.AttributeDefinition;

import java.util.UUID;

public record AttributeDefinitionResponse(
        UUID id,
        String attributeName,
        AttributeDefinition.DataType dataType,
        boolean required
) {
    public static AttributeDefinitionResponse from(AttributeDefinition attr) {
        return new AttributeDefinitionResponse(
                attr.getId(),
                attr.getAttributeName(),
                attr.getDataType(),
                attr.isRequired()
        );
    }
}

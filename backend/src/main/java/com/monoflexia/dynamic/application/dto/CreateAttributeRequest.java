package com.monoflexia.dynamic.application.dto;

import com.monoflexia.dynamic.domain.AttributeDefinition;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateAttributeRequest(
        @NotBlank(message = "Attribute name is required")
        @Size(min = 1, max = 100, message = "Attribute name must be between 1 and 100 characters")
        String attributeName,

        @NotNull(message = "Data type is required")
        AttributeDefinition.DataType dataType,

        boolean required
) {}

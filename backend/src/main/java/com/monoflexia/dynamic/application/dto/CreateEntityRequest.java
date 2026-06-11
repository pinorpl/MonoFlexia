package com.monoflexia.dynamic.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateEntityRequest(
        @NotBlank(message = "Entity name is required")
        @Size(min = 1, max = 100, message = "Entity name must be between 1 and 100 characters")
        String name,

        String description
) {}

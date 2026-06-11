package com.monoflexia.dynamic.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.UUID;

public record CreateRecordRequest(
        UUID coreRecordId,

        // A7: cap the number of properties to prevent unbounded JSONB payloads
        @NotNull(message = "Properties must not be null")
        @Size(max = 100, message = "A record may not have more than 100 properties")
        Map<String, Object> properties
) {}

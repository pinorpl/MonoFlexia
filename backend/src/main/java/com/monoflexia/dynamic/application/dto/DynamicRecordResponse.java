package com.monoflexia.dynamic.application.dto;

import com.monoflexia.dynamic.domain.DynamicRecord;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

public record DynamicRecordResponse(
        UUID id,
        UUID entityId,
        Map<String, Object> properties,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static DynamicRecordResponse from(DynamicRecord record) {
        return new DynamicRecordResponse(
                record.getId(),
                record.getEntityId(),
                record.getProperties(),
                record.getCreatedAt(),
                record.getUpdatedAt()
        );
    }
}

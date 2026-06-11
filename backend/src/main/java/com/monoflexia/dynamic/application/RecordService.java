package com.monoflexia.dynamic.application;

import com.monoflexia.dynamic.application.dto.CreateRecordRequest;
import com.monoflexia.dynamic.application.dto.DynamicRecordResponse;
import com.monoflexia.dynamic.domain.AttributeDefinition;
import com.monoflexia.dynamic.domain.DynamicRecord;
import com.monoflexia.dynamic.domain.DynamicRecordRepository;
import com.monoflexia.dynamic.domain.EntityDefinition;
import com.monoflexia.dynamic.domain.EntityDefinitionRepository;
import com.monoflexia.dynamic.domain.exception.EntityNotFoundException;
import com.monoflexia.dynamic.domain.exception.InvalidPropertyException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecordService {

    private final DynamicRecordRepository recordRepository;
    private final EntityDefinitionRepository entityRepository;

    @Transactional
    public DynamicRecordResponse createRecord(UUID entityId, CreateRecordRequest request) {
        EntityDefinition entity = entityRepository.findById(entityId)
                .orElseThrow(() -> EntityNotFoundException.byId(entityId));

        validateProperties(entity, request.properties());

        DynamicRecord record = DynamicRecord.builder()
                .entityId(entityId)
                .properties(request.properties())
                .build();

        DynamicRecord saved = recordRepository.save(record);
        return DynamicRecordResponse.from(saved);
    }

    /**
     * Returns a paginated page of records for the given entity.
     * Default page size is 20; max is 100 (enforced via @PageableDefault in the controller).
     */
    @Transactional(readOnly = true)
    public Page<DynamicRecordResponse> listByEntity(UUID entityId, Pageable pageable) {
        entityRepository.findById(entityId)
                .orElseThrow(() -> EntityNotFoundException.byId(entityId));

        return recordRepository.findAllByEntityId(entityId, pageable)
                .map(DynamicRecordResponse::from);
    }

    @Transactional(readOnly = true)
    public DynamicRecordResponse getById(UUID entityId, UUID recordId) {
        DynamicRecord record = recordRepository.findById(recordId)
                .orElseThrow(() -> EntityNotFoundException.recordById(recordId));

        if (!record.getEntityId().equals(entityId)) {
            throw EntityNotFoundException.recordById(recordId);
        }

        return DynamicRecordResponse.from(record);
    }

    // ── validation ────────────────────────────────────────────────────────────

    private void validateProperties(EntityDefinition entity, Map<String, Object> properties) {
        // M4: Reject properties not declared in the entity schema (strict mode)
        Set<String> definedNames = entity.getAttributes().stream()
                .map(AttributeDefinition::getAttributeName)
                .collect(Collectors.toSet());

        properties.keySet().stream()
                .filter(key -> !definedNames.contains(key))
                .findFirst()
                .ifPresent(undeclared -> {
                    throw InvalidPropertyException.undeclaredField(undeclared);
                });

        // Validate required fields and types
        for (AttributeDefinition attr : entity.getAttributes()) {
            if (attr.isRequired() && !properties.containsKey(attr.getAttributeName())) {
                throw InvalidPropertyException.missingRequired(attr.getAttributeName());
            }
            if (properties.containsKey(attr.getAttributeName())) {
                validateType(attr, properties.get(attr.getAttributeName()));
            }
        }
    }

    private void validateType(AttributeDefinition attr, Object value) {
        if (value == null) return;

        switch (attr.getDataType()) {
            case STRING -> {
                if (!(value instanceof String)) {
                    throw InvalidPropertyException.invalidType(attr.getAttributeName(), "STRING");
                }
            }
            case NUMBER -> {
                if (!(value instanceof Number)) {
                    throw InvalidPropertyException.invalidType(attr.getAttributeName(), "NUMBER");
                }
            }
            case BOOLEAN -> {
                if (!(value instanceof Boolean)) {
                    throw InvalidPropertyException.invalidType(attr.getAttributeName(), "BOOLEAN");
                }
            }
            case DATE -> {
                // M3: validate ISO 8601 date format, not just "is it a String?"
                if (!(value instanceof String dateStr)) {
                    throw InvalidPropertyException.invalidType(attr.getAttributeName(), "DATE (ISO 8601 string)");
                }
                try {
                    LocalDate.parse(dateStr);
                } catch (DateTimeParseException e) {
                    throw InvalidPropertyException.invalidType(
                            attr.getAttributeName(), "DATE (ISO 8601 format YYYY-MM-DD, got: '" + dateStr + "')");
                }
            }
        }
    }
}

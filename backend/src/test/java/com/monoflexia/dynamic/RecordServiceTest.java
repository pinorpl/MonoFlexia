package com.monoflexia.dynamic;

import com.monoflexia.dynamic.application.RecordService;
import com.monoflexia.dynamic.application.dto.CreateRecordRequest;
import com.monoflexia.dynamic.application.dto.DynamicRecordResponse;
import com.monoflexia.dynamic.domain.AttributeDefinition;
import com.monoflexia.dynamic.domain.DynamicRecord;
import com.monoflexia.dynamic.domain.DynamicRecordRepository;
import com.monoflexia.dynamic.domain.EntityDefinition;
import com.monoflexia.dynamic.domain.EntityDefinitionRepository;
import com.monoflexia.dynamic.domain.exception.EntityNotFoundException;
import com.monoflexia.dynamic.domain.exception.InvalidPropertyException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecordServiceTest {

    @Mock
    private DynamicRecordRepository recordRepository;

    @Mock
    private EntityDefinitionRepository entityRepository;

    @InjectMocks
    private RecordService recordService;

    private UUID entityId;
    private EntityDefinition entity;

    @BeforeEach
    void setUp() {
        entityId = UUID.randomUUID();
        entity = EntityDefinition.builder()
                .id(entityId)
                .name("Blog")
                .attributes(new ArrayList<>())
                .build();

        AttributeDefinition titleAttr = AttributeDefinition.builder()
                .id(UUID.randomUUID())
                .entityDefinition(entity)
                .attributeName("title")
                .dataType(AttributeDefinition.DataType.STRING)
                .required(true)
                .build();

        entity.getAttributes().add(titleAttr);
    }

    @Test
    void createRecord_success() {
        Map<String, Object> props = Map.of("title", "Hello World");
        CreateRecordRequest request = new CreateRecordRequest(null, props);

        DynamicRecord saved = DynamicRecord.builder()
                .id(UUID.randomUUID())
                .entityId(entityId)
                .properties(new HashMap<>(props))
                .build();

        when(entityRepository.findById(entityId)).thenReturn(Optional.of(entity));
        when(recordRepository.save(any())).thenReturn(saved);

        DynamicRecordResponse response = recordService.createRecord(entityId, request);

        assertThat(response.entityId()).isEqualTo(entityId);
        assertThat(response.properties()).containsEntry("title", "Hello World");
    }

    @Test
    void createRecord_throwsWhenRequiredPropertyMissing() {
        // "title" is required, sending only undeclared "body" should fail
        // (M4 undeclared check fires before required check for "body", but "title" is missing)
        Map<String, Object> props = Map.of("title", "valid");
        // Remove title — send an empty map instead
        CreateRecordRequest request = new CreateRecordRequest(null, new HashMap<>());
        when(entityRepository.findById(entityId)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> recordService.createRecord(entityId, request))
                .isInstanceOf(InvalidPropertyException.class)
                .hasMessageContaining("title");
    }

    @Test
    void createRecord_throwsWhenUndeclaredPropertySent() {
        // M4: "unknown_field" is not in the schema
        Map<String, Object> props = new HashMap<>();
        props.put("title", "A title");
        props.put("unknown_field", "surprise");
        CreateRecordRequest request = new CreateRecordRequest(null, props);
        when(entityRepository.findById(entityId)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> recordService.createRecord(entityId, request))
                .isInstanceOf(InvalidPropertyException.class)
                .hasMessageContaining("unknown_field");
    }

    @Test
    void createRecord_throwsWhenEntityNotFound() {
        UUID unknownId = UUID.randomUUID();
        when(entityRepository.findById(unknownId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recordService.createRecord(unknownId,
                new CreateRecordRequest(null, Map.of())))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void createRecord_throwsWhenWrongType() {
        Map<String, Object> props = new HashMap<>();
        props.put("title", 12345); // should be STRING
        CreateRecordRequest request = new CreateRecordRequest(null, props);
        when(entityRepository.findById(entityId)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> recordService.createRecord(entityId, request))
                .isInstanceOf(InvalidPropertyException.class)
                .hasMessageContaining("STRING");
    }

    @Test
    void createRecord_throwsWhenInvalidDateFormat() {
        // M3: add a DATE attribute and test bad format
        AttributeDefinition dateAttr = AttributeDefinition.builder()
                .id(UUID.randomUUID())
                .entityDefinition(entity)
                .attributeName("publishedAt")
                .dataType(AttributeDefinition.DataType.DATE)
                .required(false)
                .build();
        entity.getAttributes().add(dateAttr);

        Map<String, Object> props = new HashMap<>();
        props.put("title", "My Post");
        props.put("publishedAt", "not-a-date");
        CreateRecordRequest request = new CreateRecordRequest(null, props);
        when(entityRepository.findById(entityId)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> recordService.createRecord(entityId, request))
                .isInstanceOf(InvalidPropertyException.class)
                .hasMessageContaining("ISO 8601");
    }

    @Test
    void createRecord_acceptsValidIso8601Date() {
        AttributeDefinition dateAttr = AttributeDefinition.builder()
                .id(UUID.randomUUID())
                .entityDefinition(entity)
                .attributeName("publishedAt")
                .dataType(AttributeDefinition.DataType.DATE)
                .required(false)
                .build();
        entity.getAttributes().add(dateAttr);

        Map<String, Object> props = new HashMap<>();
        props.put("title", "My Post");
        props.put("publishedAt", "2026-06-08");

        DynamicRecord saved = DynamicRecord.builder()
                .id(UUID.randomUUID()).entityId(entityId).properties(props).build();

        when(entityRepository.findById(entityId)).thenReturn(Optional.of(entity));
        when(recordRepository.save(any())).thenReturn(saved);

        assertThat(recordService.createRecord(entityId, new CreateRecordRequest(null, props)))
                .isNotNull();
    }

    @Test
    void listByEntity_returnsPaginatedResults() {
        Pageable pageable = PageRequest.of(0, 20);
        DynamicRecord r1 = DynamicRecord.builder().id(UUID.randomUUID()).entityId(entityId)
                .properties(Map.of("title", "Post 1")).build();
        DynamicRecord r2 = DynamicRecord.builder().id(UUID.randomUUID()).entityId(entityId)
                .properties(Map.of("title", "Post 2")).build();

        when(entityRepository.findById(entityId)).thenReturn(Optional.of(entity));
        when(recordRepository.findAllByEntityId(eq(entityId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(r1, r2), pageable, 2));

        Page<DynamicRecordResponse> page = recordService.listByEntity(entityId, pageable);
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(2);
    }
}

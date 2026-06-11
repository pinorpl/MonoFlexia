package com.monoflexia.dynamic;

import com.monoflexia.dynamic.application.EntityService;
import com.monoflexia.dynamic.application.dto.CreateAttributeRequest;
import com.monoflexia.dynamic.application.dto.CreateEntityRequest;
import com.monoflexia.dynamic.application.dto.EntityDefinitionResponse;
import com.monoflexia.dynamic.domain.AttributeDefinition;
import com.monoflexia.dynamic.domain.EntityDefinition;
import com.monoflexia.dynamic.domain.EntityDefinitionRepository;
import com.monoflexia.dynamic.domain.exception.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EntityServiceTest {

    @Mock
    private EntityDefinitionRepository entityRepository;

    @InjectMocks
    private EntityService entityService;

    @Test
    void createEntity_success() {
        CreateEntityRequest request = new CreateEntityRequest("Blog", "A blog entity");

        EntityDefinition saved = EntityDefinition.builder()
                .id(UUID.randomUUID())
                .name("Blog")
                .description("A blog entity")
                .attributes(new ArrayList<>())
                .build();

        when(entityRepository.existsByName("Blog")).thenReturn(false);
        when(entityRepository.save(any())).thenReturn(saved);

        EntityDefinitionResponse response = entityService.createEntity(request);

        assertThat(response.name()).isEqualTo("Blog");
        assertThat(response.description()).isEqualTo("A blog entity");
    }

    @Test
    void createEntity_throwsWhenNameExists() {
        CreateEntityRequest request = new CreateEntityRequest("Blog", null);
        when(entityRepository.existsByName("Blog")).thenReturn(true);

        assertThatThrownBy(() -> entityService.createEntity(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Blog");
    }

    @Test
    void getById_throwsWhenNotFound() {
        UUID id = UUID.randomUUID();
        when(entityRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> entityService.getById(id))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining(id.toString());
    }

    @Test
    void getAll_returnsList() {
        List<EntityDefinition> entities = List.of(
                EntityDefinition.builder().id(UUID.randomUUID()).name("Blog").attributes(new ArrayList<>()).build(),
                EntityDefinition.builder().id(UUID.randomUUID()).name("Product").attributes(new ArrayList<>()).build()
        );
        when(entityRepository.findAll()).thenReturn(entities);

        List<EntityDefinitionResponse> responses = entityService.getAll();
        assertThat(responses).hasSize(2);
        assertThat(responses).extracting("name").containsExactlyInAnyOrder("Blog", "Product");
    }

    @Test
    void addAttribute_success() {
        UUID entityId = UUID.randomUUID();
        EntityDefinition entity = EntityDefinition.builder()
                .id(entityId)
                .name("Blog")
                .attributes(new ArrayList<>())
                .build();

        CreateAttributeRequest request = new CreateAttributeRequest("title", AttributeDefinition.DataType.STRING, true);

        AttributeDefinition attr = AttributeDefinition.builder()
                .id(UUID.randomUUID())
                .entityDefinition(entity)
                .attributeName("title")
                .dataType(AttributeDefinition.DataType.STRING)
                .required(true)
                .build();
        entity.getAttributes().add(attr);

        when(entityRepository.findById(entityId)).thenReturn(Optional.of(entity));
        when(entityRepository.save(any())).thenReturn(entity);

        var response = entityService.addAttribute(entityId, request);

        assertThat(response.attributeName()).isEqualTo("title");
        assertThat(response.dataType()).isEqualTo(AttributeDefinition.DataType.STRING);
        assertThat(response.required()).isTrue();
    }
}

package com.monoflexia.dynamic.application;

import com.monoflexia.dynamic.application.dto.AttributeDefinitionResponse;
import com.monoflexia.dynamic.application.dto.CreateAttributeRequest;
import com.monoflexia.dynamic.application.dto.CreateEntityRequest;
import com.monoflexia.dynamic.application.dto.EntityDefinitionResponse;
import com.monoflexia.dynamic.domain.AttributeDefinition;
import com.monoflexia.dynamic.domain.EntityDefinition;
import com.monoflexia.dynamic.domain.EntityDefinitionRepository;
import com.monoflexia.dynamic.domain.exception.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EntityService {

    private final EntityDefinitionRepository entityRepository;

    @Transactional
    public EntityDefinitionResponse createEntity(CreateEntityRequest request) {
        if (entityRepository.existsByName(request.name())) {
            throw new IllegalArgumentException("Entity with name '" + request.name() + "' already exists");
        }

        EntityDefinition entity = EntityDefinition.builder()
                .name(request.name())
                .description(request.description())
                .build();

        EntityDefinition saved = entityRepository.save(entity);
        return EntityDefinitionResponse.from(saved);
    }

    @Transactional
    public AttributeDefinitionResponse addAttribute(UUID entityId, CreateAttributeRequest request) {
        EntityDefinition entity = entityRepository.findById(entityId)
                .orElseThrow(() -> EntityNotFoundException.byId(entityId));

        AttributeDefinition attribute = AttributeDefinition.builder()
                .entityDefinition(entity)
                .attributeName(request.attributeName())
                .dataType(request.dataType())
                .required(request.required())
                .build();

        entity.getAttributes().add(attribute);
        EntityDefinition saved = entityRepository.save(entity);

        return saved.getAttributes().stream()
                .filter(a -> a.getAttributeName().equals(request.attributeName()))
                .findFirst()
                .map(AttributeDefinitionResponse::from)
                .orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<EntityDefinitionResponse> getAll() {
        return entityRepository.findAll().stream()
                .map(EntityDefinitionResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public EntityDefinitionResponse getById(UUID id) {
        return entityRepository.findById(id)
                .map(EntityDefinitionResponse::from)
                .orElseThrow(() -> EntityNotFoundException.byId(id));
    }
}

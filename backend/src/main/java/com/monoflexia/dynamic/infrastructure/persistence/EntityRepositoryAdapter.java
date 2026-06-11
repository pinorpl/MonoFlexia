package com.monoflexia.dynamic.infrastructure.persistence;

import com.monoflexia.dynamic.domain.EntityDefinition;
import com.monoflexia.dynamic.domain.EntityDefinitionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class EntityRepositoryAdapter implements EntityDefinitionRepository {

    private final EntityJpaRepository jpaRepository;

    @Override
    public EntityDefinition save(EntityDefinition entity) {
        return jpaRepository.save(entity);
    }

    @Override
    public Optional<EntityDefinition> findById(UUID id) {
        return jpaRepository.findById(id);
    }

    @Override
    public Optional<EntityDefinition> findByName(String name) {
        return jpaRepository.findByName(name);
    }

    @Override
    public List<EntityDefinition> findAll() {
        return jpaRepository.findAll();
    }

    @Override
    public boolean existsByName(String name) {
        return jpaRepository.existsByName(name);
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }
}

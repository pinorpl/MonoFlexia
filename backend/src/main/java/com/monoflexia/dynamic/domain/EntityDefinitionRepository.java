package com.monoflexia.dynamic.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port (domain interface) for EntityDefinition persistence.
 */
public interface EntityDefinitionRepository {

    EntityDefinition save(EntityDefinition entity);

    Optional<EntityDefinition> findById(UUID id);

    Optional<EntityDefinition> findByName(String name);

    List<EntityDefinition> findAll();

    boolean existsByName(String name);

    void deleteById(UUID id);
}

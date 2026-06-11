package com.monoflexia.dynamic.infrastructure.persistence;

import com.monoflexia.dynamic.domain.EntityDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface EntityJpaRepository extends JpaRepository<EntityDefinition, UUID> {

    Optional<EntityDefinition> findByName(String name);

    boolean existsByName(String name);
}

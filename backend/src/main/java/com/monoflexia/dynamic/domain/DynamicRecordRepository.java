package com.monoflexia.dynamic.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;

/**
 * Port (domain interface) for DynamicRecord persistence.
 */
public interface DynamicRecordRepository {

    DynamicRecord save(DynamicRecord record);

    Optional<DynamicRecord> findById(UUID id);

    /** Returns a paginated slice of records belonging to the given entity. */
    Page<DynamicRecord> findAllByEntityId(UUID entityId, Pageable pageable);

    void deleteById(UUID id);
}

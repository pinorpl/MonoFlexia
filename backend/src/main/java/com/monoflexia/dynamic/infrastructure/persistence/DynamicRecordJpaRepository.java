package com.monoflexia.dynamic.infrastructure.persistence;

import com.monoflexia.dynamic.domain.DynamicRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface DynamicRecordJpaRepository extends JpaRepository<DynamicRecord, UUID> {

    Page<DynamicRecord> findAllByEntityId(UUID entityId, Pageable pageable);
}

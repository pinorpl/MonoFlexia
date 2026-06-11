package com.monoflexia.dynamic.infrastructure.persistence;

import com.monoflexia.dynamic.domain.DynamicRecord;
import com.monoflexia.dynamic.domain.DynamicRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DynamicRecordRepositoryAdapter implements DynamicRecordRepository {

    private final DynamicRecordJpaRepository jpaRepository;

    @Override
    public DynamicRecord save(DynamicRecord record) {
        return jpaRepository.save(record);
    }

    @Override
    public Optional<DynamicRecord> findById(UUID id) {
        return jpaRepository.findById(id);
    }

    @Override
    public Page<DynamicRecord> findAllByEntityId(UUID entityId, Pageable pageable) {
        return jpaRepository.findAllByEntityId(entityId, pageable);
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }
}

package com.pms.selfservice.service.repository;

import com.pms.selfservice.domain.model.OnboardingRecord;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory repository.
 * Replace with a proper persistence adapter (JPA, MongoDB, etc.) for production.
 */
@Repository
public class InMemorySubmissionRepository implements SubmissionRepository {

    private final ConcurrentHashMap<String, OnboardingRecord> store = new ConcurrentHashMap<>();

    @Override
    public OnboardingRecord save(OnboardingRecord record) {
        store.put(record.getId(), record);
        return record;
    }

    @Override
    public Optional<OnboardingRecord> findById(String id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<OnboardingRecord> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public boolean existsById(String id) {
        return store.containsKey(id);
    }
}


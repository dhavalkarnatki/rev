package com.pms.selfservice.service.repository;

import com.pms.selfservice.domain.model.OnboardingRecord;

import java.util.List;
import java.util.Optional;

/**
 * Port for persisting onboarding submissions.
 * Default implementation is in-memory; swap for JPA/Mongo adapter in production.
 */
public interface SubmissionRepository {
    OnboardingRecord save(OnboardingRecord record);
    Optional<OnboardingRecord> findById(String id);
    List<OnboardingRecord> findAll();
    boolean existsById(String id);
}


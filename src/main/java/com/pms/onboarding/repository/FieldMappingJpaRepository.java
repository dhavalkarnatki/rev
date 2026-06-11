package com.pms.onboarding.repository;

import com.pms.onboarding.model.FieldMappingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FieldMappingJpaRepository extends JpaRepository<FieldMappingEntity, UUID> {

    List<FieldMappingEntity> findByOnboardingId(UUID onboardingId);

    Optional<FieldMappingEntity> findByOnboardingIdAndInputField(UUID onboardingId, String inputField);

    void deleteByOnboardingIdAndInputField(UUID onboardingId, String inputField);
}

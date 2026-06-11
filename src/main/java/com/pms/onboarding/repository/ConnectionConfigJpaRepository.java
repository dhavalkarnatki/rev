package com.pms.onboarding.repository;

import com.pms.onboarding.model.ConnectionConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ConnectionConfigJpaRepository extends JpaRepository<ConnectionConfigEntity, UUID> {

    Optional<ConnectionConfigEntity> findByOnboardingId(UUID onboardingId);
}

package com.pms.onboarding.repository;

import com.pms.onboarding.model.WebhookConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WebhookConfigJpaRepository extends JpaRepository<WebhookConfigEntity, UUID> {

    Optional<WebhookConfigEntity> findByOnboardingId(UUID onboardingId);
}

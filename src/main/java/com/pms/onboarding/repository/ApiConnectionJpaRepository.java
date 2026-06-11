package com.pms.onboarding.repository;

import com.pms.onboarding.model.ApiConnectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ApiConnectionJpaRepository extends JpaRepository<ApiConnectionEntity, UUID> {

    Optional<ApiConnectionEntity> findByConnectionId(UUID connectionId);
}

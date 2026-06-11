package com.pms.onboarding.repository;

import com.pms.onboarding.model.UploadedFileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface UploadedFileJpaRepository extends JpaRepository<UploadedFileEntity, UUID> {
}

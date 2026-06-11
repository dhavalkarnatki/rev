package com.pms.onboarding.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "uploaded_file")
@Getter
@Setter
public class UploadedFileEntity {

    @Id
    private UUID id;

    @Column(name = "onboarding_id", nullable = false)
    private UUID onboardingId;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "file_type")
    private String fileType;

    @Column(name = "storage_path")
    private String storagePath;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;
}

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
@Table(name = "processing_job")
@Getter
@Setter
public class ProcessingJobEntity {

    @Id
    private UUID id;

    @Column(name = "onboarding_id", nullable = false)
    private UUID onboardingId;

    @Column(name = "job_type")
    private String jobType;

    private String status;

    @Column(name = "records_processed", nullable = false)
    private long recordsProcessed;

    @Column(name = "error_count", nullable = false)
    private long errorCount;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;
}

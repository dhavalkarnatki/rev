package com.pms.onboarding.model;

import com.pms.onboarding.domain.enums.OnboardingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "onboarding")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OnboardingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "customer_name", nullable = false)
    private String customerName;

    @Column(name = "vendor_name", nullable = false)
    private String vendorName;

    @Column(name = "onboarding_code", nullable = false, unique = true, length = 20)
    private String onboardingCode;

    @Column(name = "assigned_user_id")
    private UUID assignedUserId;

    @Column(name = "go_live_date")
    private LocalDate goLiveDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OnboardingStatus status;

    @Column(name = "current_step", length = 50)
    private String currentStep;

    @Column(length = 50)
    private String frequency;

    @Column(name = "historical_required")
    private Boolean historicalRequired;

    @Column(name = "historical_sync_duration")
    private Integer historicalSyncDuration;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "data_types")
    @Builder.Default
    private List<String> dataTypes = new ArrayList<>();

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}

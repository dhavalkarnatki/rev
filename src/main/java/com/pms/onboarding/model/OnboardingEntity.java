package com.pms.onboarding.model;

import com.pms.onboarding.domain.enums.OnboardingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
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
    private UUID id;

    @Column(name = "onboarding_code", nullable = false, unique = true)
    private String onboardingCode;

    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "vendor_name")
    private String vendorName;

    @Column(name = "assigned_user")
    private String assignedUser;

    @Column(name = "go_live_date")
    private LocalDate goLiveDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OnboardingStatus status;

    private String description;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}

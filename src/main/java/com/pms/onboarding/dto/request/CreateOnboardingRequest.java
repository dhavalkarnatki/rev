package com.pms.onboarding.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateOnboardingRequest(
        @NotBlank String customerName,
        @NotBlank String vendorName,
        @NotBlank String assignedUserId,
        @NotNull LocalDate goLiveDate,
        String description
) {}

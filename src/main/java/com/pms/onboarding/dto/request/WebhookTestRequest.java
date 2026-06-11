package com.pms.onboarding.dto.request;

import jakarta.validation.constraints.NotBlank;

public record WebhookTestRequest(
        @NotBlank String onboardingId,
        @NotBlank String authenticationType,
        String username,
        String password
) {}

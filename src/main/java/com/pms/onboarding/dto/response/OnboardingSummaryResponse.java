package com.pms.onboarding.dto.response;

public record OnboardingSummaryResponse(
        String onboardingId,
        String currentStep,
        String status
) {}

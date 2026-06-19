package com.pms.onboarding.dto.response;

public record CreateOnboardingResponse(
        String id,
        String status,
        String currentStep
) {}

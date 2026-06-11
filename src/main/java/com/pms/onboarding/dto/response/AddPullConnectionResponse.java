package com.pms.onboarding.dto.response;

public record AddPullConnectionResponse(
        String connectionId,
        String onboardingId,
        String endpointUrl,
        String authenticationType,
        String status
) {}

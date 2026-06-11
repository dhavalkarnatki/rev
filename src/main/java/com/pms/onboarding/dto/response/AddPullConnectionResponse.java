package com.pms.onboarding.dto.response;

import java.util.UUID;

public record AddPullConnectionResponse(
        UUID connectionId,
        String onboardingId,
        String endpointUrl,
        String authenticationType,
        String status
) {}

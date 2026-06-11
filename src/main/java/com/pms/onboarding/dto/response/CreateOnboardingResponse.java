package com.pms.onboarding.dto.response;

import java.time.Instant;

public record CreateOnboardingResponse(
        String onboardingId,
        String status,
        Instant createdAt
) {}

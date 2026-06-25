package com.pms.onboarding.dto.response;

public record AddPushConnectionResponse(
        String connectionId,
        String onboardingId,
        String webhookUrl,
        String authenticationType,
        String status
) {}


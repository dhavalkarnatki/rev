package com.pms.onboarding.dto.response;

public record AddFtpConnectionResponse(
        String connectionId,
        String onboardingId,
        String host,
        Integer port,
        String protocol,
        String status
) {}


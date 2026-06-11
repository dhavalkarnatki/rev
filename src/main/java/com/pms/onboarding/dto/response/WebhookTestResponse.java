package com.pms.onboarding.dto.response;

public record WebhookTestResponse(
        String webhookUrl,
        boolean testPayloadSent,
        boolean received,
        long responseTimeMs
) {}

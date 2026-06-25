package com.pms.onboarding.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

public record AddPushConnectionRequest(
        @NotBlank String onboardingId,
        @NotBlank String webhookUrl,
        @NotBlank String authenticationType, // NONE, API_KEY, HMAC, OAUTH
        Map<String, String> headers,
        String apiKeyHeaderName,
        String apiKey,
        String hmacSecret,
        String oauthToken,
        Map<String, String> sslConfig,
        List<String> ipWhitelist,
        String samplePayload,
        @NotNull Integer connectionTimeout
) {}


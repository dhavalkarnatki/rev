package com.pms.onboarding.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record AddPullConnectionRequest(
        @NotBlank String onboardingId,
        @NotBlank String endpointUrl,
        @NotBlank String authenticationType,
        String username,
        String password,
        Map<String, String> headers,
        @NotNull Integer connectionTimeout
) {}

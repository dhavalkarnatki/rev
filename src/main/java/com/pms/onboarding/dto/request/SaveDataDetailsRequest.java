package com.pms.onboarding.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record SaveDataDetailsRequest(
        @NotEmpty List<String> dataTypes,
        @NotBlank String frequency,
        @NotNull Boolean historicalRequired,
        @NotNull Integer historicalSyncDuration
) {}

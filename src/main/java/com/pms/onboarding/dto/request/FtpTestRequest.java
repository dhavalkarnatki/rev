package com.pms.onboarding.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record FtpTestRequest(
        @NotBlank String host,
        @NotNull Integer port,
        @NotBlank String protocol,
        @NotBlank String username,
        @NotBlank String password,
        @NotBlank String folderPath
) {}

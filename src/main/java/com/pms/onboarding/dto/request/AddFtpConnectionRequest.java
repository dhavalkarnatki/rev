package com.pms.onboarding.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record AddFtpConnectionRequest(
        @NotBlank String onboardingId,
        @NotBlank String host,
        Integer port,
        @NotBlank String protocol, // FTP, SFTP, FTPS
        String username,
        String password,
        String privateKey,
        Map<String, String> sslConfig,
        @NotNull Integer connectionTimeout
) {}


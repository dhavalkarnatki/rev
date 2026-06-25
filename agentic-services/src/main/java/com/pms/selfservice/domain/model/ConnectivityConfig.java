package com.pms.selfservice.domain.model;

import com.pms.selfservice.domain.enums.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Connectivity configuration for a PMS integration.
 * Contains all fields needed for API_PULL, API_PUSH, or SFTP setup.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConnectivityConfig {

    @NotNull
    private ConnectivityMethod method;

    // ── API / HTTP fields ──────────────────────────────────────────────────
    private String endpointUrl;
    private String callbackUrl;

    @NotNull
    private AuthMethod authMethod;

    private String apiKey;
    private String apiKeyHeader;  // default: "X-API-Key"
    private String username;
    private String password;
    private String bearerToken;

    // OAuth2 client credentials
    private String oauthTokenUrl;
    private String oauthClientId;
    private String oauthClientSecret;
    private String oauthScope;

    // ── SFTP fields ────────────────────────────────────────────────────────
    private String host;

    @Min(1)
    @Max(65535)
    private Integer port;

    private String sshPrivateKey;
    private String remoteDirectory;
    private String filePattern;

    // ── Data semantics ─────────────────────────────────────────────────────
    private InputFormat inputFormat;
    private List<DataType> dataTypes;
    private Frequency frequency;

    // ─�� Extra HTTP metadata ────────────────────────────────────────────────
    private Map<String, String> customHeaders;
    private Map<String, String> queryParams;
}


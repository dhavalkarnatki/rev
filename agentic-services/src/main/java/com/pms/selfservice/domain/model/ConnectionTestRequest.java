package com.pms.selfservice.domain.model;

import com.pms.selfservice.domain.enums.AuthMethod;
import com.pms.selfservice.domain.enums.ConnectivityMethod;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for the connection-test endpoint.
 * Contains only the fields needed to perform a live connectivity check.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConnectionTestRequest {

    @NotNull(message = "Connectivity method is required")
    private ConnectivityMethod method;

    // API / URL target
    private String endpointUrl;

    // SFTP host
    private String host;

    @Min(1)
    @Max(65535)
    private Integer port;

    @NotNull(message = "Auth method is required")
    private AuthMethod authMethod;

    private String username;
    private String password;
    private String apiKey;
    private String apiKeyHeader;
    private String bearerToken;
    private String oauthTokenUrl;
    private String oauthClientId;
    private String oauthClientSecret;
    private String oauthScope;
    private String sshPrivateKey;
    private String remoteDirectory;
}


package com.pms.selfservice.domain.enums;

import lombok.Getter;

@Getter
public enum AuthMethod {
    NONE("None", "No authentication required"),
    API_KEY("API Key", "Static API key passed in header or query param"),
    BASIC("Basic Auth", "HTTP Basic Authentication (username + password)"),
    BEARER("Bearer Token", "Bearer token in Authorization header"),
    OAUTH2_CLIENT_CREDENTIALS("OAuth2 Client Credentials", "OAuth 2.0 client credentials flow"),
    SSH_KEY("SSH Key", "SSH private key for SFTP authentication"),
    PASSWORD("Password", "Password-based authentication (SFTP)");

    private final String displayName;
    private final String description;

    AuthMethod(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }
}


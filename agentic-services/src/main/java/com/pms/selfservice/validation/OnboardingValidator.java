package com.pms.selfservice.validation;

import com.pms.selfservice.domain.enums.AuthMethod;
import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.model.ConnectivityConfig;
import com.pms.selfservice.domain.model.OnboardingSubmissionRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Domain-level validator for onboarding submissions.
 * Runs after Bean Validation and applies business rules.
 */
@Component
public class OnboardingValidator {

    /**
     * Validate a submission request.
     * @return list of validation messages; empty list means valid
     */
    public List<String> validate(OnboardingSubmissionRequest request) {
        List<String> issues = new ArrayList<>();
        if (request == null) {
            issues.add("Request body must not be null");
            return issues;
        }

        validatePropertyCode(request.getPropertyCode(), issues);
        validateConnectivity(request.getConnectivityConfig(), issues);
        return issues;
    }

    private void validatePropertyCode(String code, List<String> issues) {
        if (code != null && !code.matches("[A-Za-z0-9_-]{1,20}")) {
            issues.add("propertyCode must be alphanumeric (letters, digits, _ or -), max 20 chars");
        }
    }

    private void validateConnectivity(ConnectivityConfig cfg, List<String> issues) {
        if (cfg == null) return;

        ConnectivityMethod method = cfg.getMethod();
        AuthMethod auth = cfg.getAuthMethod();

        switch (method) {
            case API_PULL, API_PUSH -> {
                validateUrl(cfg.getEndpointUrl(), "endpointUrl", issues);
                if (auth != null) {
                    switch (auth) {
                        case API_KEY -> {
                            if (!StringUtils.hasText(cfg.getApiKey()))
                                issues.add("apiKey is required when authMethod=API_KEY");
                        }
                        case BASIC -> {
                            if (!StringUtils.hasText(cfg.getUsername()))
                                issues.add("username is required for BASIC auth");
                            if (!StringUtils.hasText(cfg.getPassword()))
                                issues.add("password is required for BASIC auth");
                        }
                        case BEARER -> {
                            if (!StringUtils.hasText(cfg.getBearerToken()))
                                issues.add("bearerToken is required when authMethod=BEARER");
                        }
                        case OAUTH2_CLIENT_CREDENTIALS -> {
                            if (!StringUtils.hasText(cfg.getOauthTokenUrl()))
                                issues.add("oauthTokenUrl is required for OAUTH2_CLIENT_CREDENTIALS");
                            if (!StringUtils.hasText(cfg.getOauthClientId()))
                                issues.add("oauthClientId is required for OAUTH2_CLIENT_CREDENTIALS");
                            if (!StringUtils.hasText(cfg.getOauthClientSecret()))
                                issues.add("oauthClientSecret is required for OAUTH2_CLIENT_CREDENTIALS");
                        }
                        default -> {} // NONE is fine
                    }
                }
            }
            case SFTP -> {
                if (!StringUtils.hasText(cfg.getHost()))
                    issues.add("host is required for SFTP connectivity");
                if (!StringUtils.hasText(cfg.getUsername()))
                    issues.add("username is required for SFTP connectivity");
                if (!StringUtils.hasText(cfg.getRemoteDirectory()))
                    issues.add("remoteDirectory is required for SFTP connectivity");
                if (cfg.getPort() != null && (cfg.getPort() < 1 || cfg.getPort() > 65535))
                    issues.add("SFTP port must be between 1 and 65535");
                if (auth == AuthMethod.PASSWORD && !StringUtils.hasText(cfg.getPassword()))
                    issues.add("password is required when SFTP authMethod=PASSWORD");
                if (auth == AuthMethod.SSH_KEY && !StringUtils.hasText(cfg.getSshPrivateKey()))
                    issues.add("sshPrivateKey is required when SFTP authMethod=SSH_KEY");
            }
        }
    }

    private void validateUrl(String url, String fieldName, List<String> issues) {
        if (!StringUtils.hasText(url)) {
            issues.add(fieldName + " is required");
            return;
        }
        try {
            URI parsed = new URI(url);
            if (!"https".equalsIgnoreCase(parsed.getScheme()) && !"http".equalsIgnoreCase(parsed.getScheme())) {
                issues.add(fieldName + " must use http or https scheme");
            }
        } catch (Exception e) {
            issues.add(fieldName + " is not a valid URL");
        }
    }
}


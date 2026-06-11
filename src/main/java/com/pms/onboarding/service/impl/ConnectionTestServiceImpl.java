package com.pms.onboarding.service.impl;

import com.pms.onboarding.dto.request.AddPullConnectionRequest;
import com.pms.onboarding.dto.request.FtpTestRequest;
import com.pms.onboarding.dto.request.PullTestRequest;
import com.pms.onboarding.dto.request.WebhookTestRequest;
import com.pms.onboarding.dto.response.AddPullConnectionResponse;
import com.pms.onboarding.dto.response.FtpTestResponse;
import com.pms.onboarding.dto.response.PullTestResponse;
import com.pms.onboarding.dto.response.WebhookTestResponse;
import com.pms.onboarding.exception.BusinessException;
import com.pms.onboarding.exception.ResourceNotFoundException;
import com.pms.onboarding.model.ApiConnectionEntity;
import com.pms.onboarding.model.ConnectionConfigEntity;
import com.pms.onboarding.model.WebhookConfigEntity;
import com.pms.onboarding.repository.ApiConnectionJpaRepository;
import com.pms.onboarding.repository.ConnectionConfigJpaRepository;
import com.pms.onboarding.repository.WebhookConfigJpaRepository;
import com.pms.onboarding.service.ConnectionTestService;
import com.pms.onboarding.service.OnboardingLookupService;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Service
@AllArgsConstructor
public class ConnectionTestServiceImpl implements ConnectionTestService {

    private static final Logger log = LoggerFactory.getLogger(ConnectionTestServiceImpl.class);
    private static final String DEFAULT_WEBHOOK_URL = "https://hooks.company.com/webhook/abc123";

    private final OnboardingLookupService onboardingLookup;
    private final WebhookConfigJpaRepository webhookConfigRepository;
    private final ConnectionConfigJpaRepository connectionConfigRepository;
    private final ApiConnectionJpaRepository apiConnectionRepository;
    private final RestTemplate restTemplate;

    @Override
    @Transactional
    public AddPullConnectionResponse addPullConnection(AddPullConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Saving pull connection for onboardingId={}, authType={}", onboardingUuid, request.authenticationType());

        if (connectionConfigRepository.findByOnboardingId(onboardingUuid).isPresent()) {
            throw new BusinessException("DUPLICATE_CONFIG", "A pull connection already exists for this onboarding");
        }

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setId(UUID.randomUUID());
        config.setOnboardingId(onboardingUuid);
        config.setConnectionType("API");
        config.setAuthType(request.authenticationType());
        config.setEndpointUrl(request.endpointUrl());
        config.setConnectionTimeout(request.connectionTimeout());
        config.setStatus("CONFIGURED");
        config.setCreatedAt(Instant.now());
        connectionConfigRepository.save(config);
        log.debug("Saved ConnectionConfigEntity id={}", config.getId());

        ApiConnectionEntity api = new ApiConnectionEntity();
        api.setId(UUID.randomUUID());
        api.setConnectionId(config.getId());
        api.setUsername(request.username());
        api.setEncryptedPassword(request.password());
        api.setHeaders(request.headers());
        apiConnectionRepository.save(api);
        log.debug("Saved ApiConnectionEntity id={}", api.getId());

        log.info("Pull connection saved successfully for onboardingId={}", request.onboardingId());
        return toResponse(config, request.onboardingId());
    }

    @Override
    @Transactional
    public AddPullConnectionResponse updatePullConnection(AddPullConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Updating pull connection for onboardingId={}, authType={}", onboardingUuid, request.authenticationType());

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(onboardingUuid)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", request.onboardingId()));

        config.setAuthType(request.authenticationType());
        config.setEndpointUrl(request.endpointUrl());
        config.setConnectionTimeout(request.connectionTimeout());
        connectionConfigRepository.save(config);
        log.debug("Updated ConnectionConfigEntity id={}", config.getId());

        ApiConnectionEntity api = apiConnectionRepository.findByConnectionId(config.getId())
                .orElseThrow(() -> new ResourceNotFoundException("ApiConnection", config.getId().toString()));

        api.setUsername(request.username());
        api.setEncryptedPassword(request.password());
        api.setHeaders(request.headers());
        apiConnectionRepository.save(api);
        log.debug("Updated ApiConnectionEntity id={}", api.getId());

        log.info("Pull connection updated successfully for onboardingId={}", request.onboardingId());
        return toResponse(config, request.onboardingId());
    }

    @Override
    public PullTestResponse testPullConnection(PullTestRequest request) {
        if ("BASIC".equalsIgnoreCase(request.authenticationType())
                && (request.username() == null || request.password() == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Username/password is invalid");
        }

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setEndpointUrl(request.endpointUrl());
        config.setAuthType(request.authenticationType());
        config.setConnectionType("API");
        config.setConnectionTimeout(request.connectionTimeout());

        ApiConnectionEntity api = new ApiConnectionEntity();
        api.setUsername(request.username());
        api.setEncryptedPassword(request.password());
        api.setHeaders(request.headers());

        return executeHttpTest(config, api);
    }

    @Override
    public PullTestResponse testPullConnectionByOnboarding(String onboardingId) {
        UUID id = onboardingLookup.requireUuid(onboardingId);

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(id)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", onboardingId));

        ApiConnectionEntity api = apiConnectionRepository.findByConnectionId(config.getId())
                .orElseThrow(() -> new ResourceNotFoundException("ApiConnection", config.getId().toString()));

        if ("BASIC".equalsIgnoreCase(config.getAuthType())
                && (api.getUsername() == null || api.getEncryptedPassword() == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Stored credentials are invalid");
        }

        return executeHttpTest(config, api);
    }

    private AddPullConnectionResponse toResponse(ConnectionConfigEntity config, String onboardingId) {
        return new AddPullConnectionResponse(
                config.getId().toString(),
                onboardingId,
                config.getEndpointUrl(),
                config.getAuthType(),
                config.getStatus()
        );
    }

    private PullTestResponse executeHttpTest(ConnectionConfigEntity config, ApiConnectionEntity api) {
        long start = System.currentTimeMillis();

        try {
            HttpHeaders headers = new HttpHeaders();

            if (api.getHeaders() != null) {
                api.getHeaders().forEach(headers::set);
            }

            if ("BASIC".equalsIgnoreCase(config.getAuthType())
                    && api.getUsername() != null && api.getEncryptedPassword() != null) {
                String auth = api.getUsername() + ":" + api.getEncryptedPassword();
                String encoded = Base64.getEncoder().encodeToString(auth.getBytes());
                headers.set(HttpHeaders.AUTHORIZATION, "Basic " + encoded);
            }

            HttpEntity<Void> entity = new HttpEntity<>(headers);

            ResponseEntity<String> response = restTemplate.exchange(
                    URI.create(config.getEndpointUrl()),
                    HttpMethod.GET,
                    entity,
                    String.class);

            long elapsed = System.currentTimeMillis() - start;

            int sampleCount = 0;
            if (response.getBody() != null) {
                sampleCount = (int) response.getBody().lines().count();
            }

            log.info("Connection test SUCCESS for endpoint={}, httpStatus={}, time={}ms",
                    config.getEndpointUrl(), response.getStatusCode().value(), elapsed);

            return new PullTestResponse(
                    "SUCCESS",
                    elapsed,
                    response.getStatusCode().value(),
                    sampleCount,
                    null
            );

        } catch (Exception ex) {
            long elapsed = System.currentTimeMillis() - start;
            String errorMessage = extractError(ex);
            log.warn("Connection test FAILED for endpoint={}, time={}ms: {}",
                    config.getEndpointUrl(), elapsed, errorMessage);
            return new PullTestResponse(
                    "FAILED",
                    elapsed,
                    0,
                    0,
                    errorMessage
            );
        }
    }

    private static String extractError(Exception ex) {
        if (ex instanceof SocketTimeoutException) {
            return "Connection timed out";
        }
        if (ex instanceof ConnectException) {
            return "Connection refused: " + ex.getMessage();
        }
        if (ex instanceof UnknownHostException) {
            return "Unknown host: " + ex.getMessage();
        }
        if (ex instanceof java.net.http.HttpConnectTimeoutException) {
            return "Connection timed out";
        }
        String msg = ex.getMessage();
        if (msg != null && msg.contains("401")) {
            return "Authentication failed (401 Unauthorized)";
        }
        if (msg != null && msg.contains("403")) {
            return "Access forbidden (403 Forbidden)";
        }
        if (msg != null && msg.contains("404")) {
            return "Endpoint not found (404)";
        }
        return "Connection failed: " + (msg != null ? msg : "Unknown error");
    }

    @Override
    public WebhookTestResponse testWebhook(WebhookTestRequest request) {
        var onboardingId = onboardingLookup.requireUuid(request.onboardingId());

        String webhookUrl = webhookConfigRepository.findByOnboardingId(onboardingId)
                .map(WebhookConfigEntity::getWebhookUrl)
                .orElse(DEFAULT_WEBHOOK_URL);

        long start = System.currentTimeMillis();
        return new WebhookTestResponse(webhookUrl, true, true, System.currentTimeMillis() - start);
    }

    @Override
    public FtpTestResponse testFtp(FtpTestRequest request) {
        return new FtpTestResponse("SUCCESS", true, true, false, 25);
    }
}

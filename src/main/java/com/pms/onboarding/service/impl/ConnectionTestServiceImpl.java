package com.pms.onboarding.service.impl;

import com.pms.onboarding.dto.request.AddPullConnectionRequest;
import com.pms.onboarding.dto.request.FtpTestRequest;
import com.pms.onboarding.dto.request.PullTestRequest;
import com.pms.onboarding.dto.request.WebhookTestRequest;
import com.pms.onboarding.dto.response.AddPullConnectionResponse;
import com.pms.onboarding.dto.response.FtpTestResponse;
import com.pms.onboarding.dto.response.PullTestResponse;
import com.pms.onboarding.dto.response.WebhookTestResponse;
import com.pms.onboarding.dto.response.AddFtpConnectionResponse;
import com.pms.onboarding.exception.BusinessException;
import com.pms.onboarding.exception.ResourceNotFoundException;
import com.pms.onboarding.model.ConnectionConfigEntity;
import com.pms.onboarding.repository.ConnectionConfigJpaRepository;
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
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@AllArgsConstructor
public class ConnectionTestServiceImpl implements ConnectionTestService {

    private static final Logger log = LoggerFactory.getLogger(ConnectionTestServiceImpl.class);
    private static final String DEFAULT_WEBHOOK_URL = "https://hooks.company.com/webhook/abc123";

    private final OnboardingLookupService onboardingLookup;
    private final ConnectionConfigJpaRepository connectionConfigRepository;
    private final RestTemplate restTemplate;

    @Override
    @Transactional
    public AddPullConnectionResponse addPullConnection(AddPullConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Saving pull connection for onboardingId={}, authType={}", onboardingUuid, request.authenticationType());

        if (connectionConfigRepository.findByOnboardingId(onboardingUuid).isPresent()) {
            throw new BusinessException("DUPLICATE_CONFIG", "A pull connection already exists for this onboarding");
        }

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("endpointUrl", request.endpointUrl());
        configJson.put("authType", request.authenticationType());
        configJson.put("username", request.username());
        configJson.put("password", request.password());
        if (request.headers() != null) {
            configJson.put("headers", request.headers());
        }
        configJson.put("connectionTimeout", request.connectionTimeout());

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setId(UUID.randomUUID());
        config.setOnboardingId(onboardingUuid);
        config.setConnectionType("API");
        config.setConnectionConfig(configJson);
        config.setStatus("CONFIGURED");
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        connectionConfigRepository.save(config);
        log.debug("Saved ConnectionConfigEntity id={}", config.getId());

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

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("endpointUrl", request.endpointUrl());
        configJson.put("authType", request.authenticationType());
        configJson.put("username", request.username());
        configJson.put("password", request.password());
        if (request.headers() != null) {
            configJson.put("headers", request.headers());
        }
        configJson.put("connectionTimeout", request.connectionTimeout());

        config.setConnectionConfig(configJson);
        config.setUpdatedAt(Instant.now());
        connectionConfigRepository.save(config);
        log.debug("Updated ConnectionConfigEntity id={}", config.getId());

        log.info("Pull connection updated successfully for onboardingId={}", request.onboardingId());
        return toResponse(config, request.onboardingId());
    }

    @Override
    @Transactional
    public AddFtpConnectionResponse addFtpConnection(com.pms.onboarding.dto.request.AddFtpConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Saving ftp connection for onboardingId={}, protocol={}", onboardingUuid, request.protocol());

        if (connectionConfigRepository.findByOnboardingId(onboardingUuid).isPresent()) {
            throw new BusinessException("DUPLICATE_CONFIG", "A connection already exists for this onboarding");
        }

        // default ports
        Integer port = request.port();
        if (port == null) {
            if ("SFTP".equalsIgnoreCase(request.protocol())) {
                port = 22;
            } else {
                port = 21;
            }
        }

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("host", request.host());
        configJson.put("port", port);
        configJson.put("protocol", request.protocol());
        configJson.put("username", request.username());
        configJson.put("password", request.password());
        configJson.put("privateKey", request.privateKey());
        if (request.sslConfig() != null) {
            configJson.put("sslConfig", request.sslConfig());
        }
        configJson.put("connectionTimeout", request.connectionTimeout());

        // basic validation
        if ("FTP".equalsIgnoreCase(request.protocol()) || "FTPS".equalsIgnoreCase(request.protocol())) {
            if (request.username() == null || request.password() == null) {
                throw new BusinessException("INVALID_CREDENTIALS", "Username/password is required for FTP/FTPS");
            }
        }
        if ("SFTP".equalsIgnoreCase(request.protocol())) {
            if (request.privateKey() == null && (request.username() == null || request.password() == null)) {
                throw new BusinessException("INVALID_CREDENTIALS", "SFTP requires a privateKey or username/password");
            }
        }

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setId(UUID.randomUUID());
        config.setOnboardingId(onboardingUuid);
        config.setConnectionType("FTP");
        config.setConnectionConfig(configJson);
        config.setStatus("CONFIGURED");
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        connectionConfigRepository.save(config);
        log.debug("Saved FTP ConnectionConfigEntity id={}", config.getId());

        log.info("FTP connection saved successfully for onboardingId={}", request.onboardingId());
        return toFtpResponse(config, request.onboardingId());
    }

    @Override
    @Transactional
    public AddFtpConnectionResponse updateFtpConnection(com.pms.onboarding.dto.request.AddFtpConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Updating ftp connection for onboardingId={}, protocol={}", onboardingUuid, request.protocol());

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(onboardingUuid)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", request.onboardingId()));

        Integer port = request.port();
        if (port == null) {
            if ("SFTP".equalsIgnoreCase(request.protocol())) {
                port = 22;
            } else {
                port = 21;
            }
        }

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("host", request.host());
        configJson.put("port", port);
        configJson.put("protocol", request.protocol());
        configJson.put("username", request.username());
        configJson.put("password", request.password());
        configJson.put("privateKey", request.privateKey());
        if (request.sslConfig() != null) {
            configJson.put("sslConfig", request.sslConfig());
        }
        configJson.put("connectionTimeout", request.connectionTimeout());

        config.setConnectionConfig(configJson);
        config.setUpdatedAt(Instant.now());
        connectionConfigRepository.save(config);
        log.debug("Updated FTP ConnectionConfigEntity id={}", config.getId());

        log.info("FTP connection updated successfully for onboardingId={}", request.onboardingId());
        return toFtpResponse(config, request.onboardingId());
    }

    @Override
    public PullTestResponse testPullConnection(PullTestRequest request) {
        if ("BASIC".equalsIgnoreCase(request.authenticationType())
                && (request.username() == null || request.password() == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Username/password is invalid");
        }

        return executeHttpTest(
                request.endpointUrl(),
                request.authenticationType(),
                request.username(),
                request.password(),
                request.headers()
        );
    }

    @Override
    public PullTestResponse testPullConnectionByOnboarding(String onboardingId) {
        UUID id = onboardingLookup.requireUuid(onboardingId);

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(id)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", onboardingId));

        Map<String, Object> cfg = config.getConnectionConfig();
        if (cfg == null) {
            throw new BusinessException("MISSING_CONFIG", "No connection configuration found");
        }

        String endpointUrl = (String) cfg.get("endpointUrl");
        String authType = (String) cfg.get("authType");
        String username = (String) cfg.get("username");
        String password = (String) cfg.get("password");
        @SuppressWarnings("unchecked")
        Map<String, String> headers = (Map<String, String>) cfg.get("headers");

        if ("BASIC".equalsIgnoreCase(authType)
                && (username == null || password == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Stored credentials are invalid");
        }

        return executeHttpTest(endpointUrl, authType, username, password, headers);
    }

    private AddPullConnectionResponse toResponse(ConnectionConfigEntity config, String onboardingId) {
        Map<String, Object> cfg = config.getConnectionConfig();
        return new AddPullConnectionResponse(
                config.getId().toString(),
                onboardingId,
                cfg != null ? (String) cfg.get("endpointUrl") : null,
                cfg != null ? (String) cfg.get("authType") : null,
                config.getStatus()
        );
    }

    private AddFtpConnectionResponse toFtpResponse(ConnectionConfigEntity config, String onboardingId) {
        Map<String, Object> cfg = config.getConnectionConfig();
        Integer port = null;
        if (cfg != null) {
            Object p = cfg.get("port");
            if (p instanceof Integer) port = (Integer) p;
            else if (p instanceof Number) port = ((Number) p).intValue();
        }
        return new AddFtpConnectionResponse(
                config.getId().toString(),
                onboardingId,
                cfg != null ? (String) cfg.get("host") : null,
                port,
                cfg != null ? (String) cfg.get("protocol") : null,
                config.getStatus()
        );
    }

    private PullTestResponse executeHttpTest(String endpointUrl, String authType,
                                              String username, String password,
                                              Map<String, String> headers) {
        long start = System.currentTimeMillis();

        try {
            HttpHeaders httpHeaders = new HttpHeaders();

            if (headers != null) {
                headers.forEach(httpHeaders::set);
            }

            if ("BASIC".equalsIgnoreCase(authType)
                    && username != null && password != null) {
                String auth = username + ":" + password;
                String encoded = Base64.getEncoder().encodeToString(auth.getBytes());
                httpHeaders.set(HttpHeaders.AUTHORIZATION, "Basic " + encoded);
            }

            HttpEntity<Void> entity = new HttpEntity<>(httpHeaders);

            ResponseEntity<String> response = restTemplate.exchange(
                    URI.create(endpointUrl),
                    HttpMethod.GET,
                    entity,
                    String.class);

            long elapsed = System.currentTimeMillis() - start;

            int sampleCount = 0;
            if (response.getBody() != null) {
                sampleCount = (int) response.getBody().lines().count();
            }

            log.info("Connection test SUCCESS for endpoint={}, httpStatus={}, time={}ms",
                    endpointUrl, response.getStatusCode().value(), elapsed);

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
                    endpointUrl, elapsed, errorMessage);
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

        String webhookUrl = DEFAULT_WEBHOOK_URL;

        long start = System.currentTimeMillis();
        return new WebhookTestResponse(webhookUrl, true, true, System.currentTimeMillis() - start);
    }

    @Override
    public FtpTestResponse testFtp(FtpTestRequest request) {
        return new FtpTestResponse("SUCCESS", true, true, false, 25);
    }

    @Override
    public FtpTestResponse testFtpByOnboarding(String onboardingId) {
        UUID id = onboardingLookup.requireUuid(onboardingId);

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(id)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", onboardingId));

        Map<String, Object> cfg = config.getConnectionConfig();
        if (cfg == null) {
            throw new BusinessException("MISSING_CONFIG", "No connection configuration found");
        }

        String host = (String) cfg.get("host");
        Integer port = null;
        if (cfg.get("port") instanceof Number) {
            port = ((Number) cfg.get("port")).intValue();
        }
        String protocol = (String) cfg.get("protocol");
        String username = (String) cfg.get("username");
        String password = (String) cfg.get("password");
        String folderPath = cfg.get("folderPath") != null ? (String) cfg.get("folderPath") : "/";

        if (host == null) {
            throw new BusinessException("INVALID_CONFIG", "Host is missing in FTP config");
        }
        if (port == null) {
            if ("SFTP".equalsIgnoreCase(protocol)) port = 22; else port = 21;
        }

        // Build FtpTestRequest and delegate to existing testFtp
        FtpTestRequest req = new FtpTestRequest(host, port, protocol, username, password, folderPath);
        return testFtp(req);
    }
}

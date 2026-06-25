package com.pms.onboarding.service.impl;

import com.pms.onboarding.dto.request.AddPullConnectionRequest;
import com.pms.onboarding.dto.request.PullTestRequest;
import com.pms.onboarding.dto.response.AddPullConnectionResponse;
import com.pms.onboarding.dto.response.PullTestResponse;
import com.pms.onboarding.exception.BusinessException;
import com.pms.onboarding.exception.ResourceNotFoundException;
import com.pms.onboarding.model.ConnectionConfigEntity;
import com.pms.onboarding.repository.ConnectionConfigJpaRepository;
import com.pms.onboarding.service.OnboardingLookupService;
import com.pms.onboarding.service.PullConnectionService;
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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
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
public class PullConnectionServiceImpl implements PullConnectionService {

    private static final Logger log = LoggerFactory.getLogger(PullConnectionServiceImpl.class);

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

        validateAuthFields(request.authenticationType(), request);

        Map<String, Object> configJson = buildConfigJson(request);
        configJson.put("connectionTimeout", request.connectionTimeout());

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setOnboardingId(onboardingUuid);
        config.setConnectionType("API");
        config.setConnectionConfig(configJson);
        config.setStatus("CONFIGURED");
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        config = connectionConfigRepository.save(config);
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

        validateAuthFields(request.authenticationType(), request);

        Map<String, Object> configJson = buildConfigJson(request);
        configJson.put("connectionTimeout", request.connectionTimeout());

        config.setConnectionConfig(configJson);
        config.setUpdatedAt(Instant.now());
        connectionConfigRepository.save(config);
        log.debug("Updated ConnectionConfigEntity id={}", config.getId());

        log.info("Pull connection updated successfully for onboardingId={}", request.onboardingId());
        return toResponse(config, request.onboardingId());
    }

    @Override
    public PullTestResponse testPullConnection(PullTestRequest request) {
        validateTestAuthFields(request.authenticationType(), request);

        return executeHttpTest(
                request.endpointUrl(),
                request.authenticationType(),
                request.username(),
                request.password(),
                request.apiKey(),
                request.apiKeyHeaderName(),
                request.bearerToken(),
                request.signatureAccessKey(),
                request.signatureSecretKey(),
                request.signatureAlgorithm(),
                request.signatureSignedHeaders(),
                request.signatureIncludePayload() != null && request.signatureIncludePayload(),
                request.signatureTimestamp(),
                request.signatureNonce(),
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
        String apiKey = (String) cfg.get("apiKey");
        String apiKeyHeaderName = (String) cfg.get("apiKeyHeaderName");
        String bearerToken = (String) cfg.get("bearerToken");
        String signAccessKey = (String) cfg.get("signatureAccessKey");
        String signSecretKey = (String) cfg.get("signatureSecretKey");
        String signAlgorithm = (String) cfg.get("signatureAlgorithm");
        String signSignedHeaders = (String) cfg.get("signatureSignedHeaders");
        Boolean signIncludePayload = (Boolean) cfg.get("signatureIncludePayload");
        String signTimestamp = (String) cfg.get("signatureTimestamp");
        String signNonce = (String) cfg.get("signatureNonce");
        @SuppressWarnings("unchecked")
        Map<String, String> headers = (Map<String, String>) cfg.get("headers");

        if ("BASIC".equalsIgnoreCase(authType)
                && (username == null || password == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Stored credentials are invalid");
        }
        if ("API_KEY".equalsIgnoreCase(authType)
                && (apiKey == null || apiKeyHeaderName == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Stored API key credentials are invalid");
        }
        if ("BEARER_TOKEN".equalsIgnoreCase(authType) && bearerToken == null) {
            throw new BusinessException("INVALID_CREDENTIALS", "Stored bearer token is invalid");
        }
        if ("CUSTOM_SIGNATURE".equalsIgnoreCase(authType)
                && (signAccessKey == null || signSecretKey == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Stored signature credentials are invalid");
        }

        return executeHttpTest(endpointUrl, authType, username, password,
                apiKey, apiKeyHeaderName, bearerToken,
                signAccessKey, signSecretKey, signAlgorithm,
                signSignedHeaders, signIncludePayload != null && signIncludePayload,
                signTimestamp, signNonce, headers);
    }

    private void validateAuthFields(String authType, AddPullConnectionRequest request) {
        if ("API_KEY".equalsIgnoreCase(authType)
                && (request.apiKey() == null || request.apiKeyHeaderName() == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "API key and header name are required for API_KEY auth");
        }
        if ("BEARER_TOKEN".equalsIgnoreCase(authType) && request.bearerToken() == null) {
            throw new BusinessException("INVALID_CREDENTIALS", "Bearer token is required for BEARER_TOKEN auth");
        }
        if ("CUSTOM_SIGNATURE".equalsIgnoreCase(authType)
                && (request.signatureAccessKey() == null || request.signatureSecretKey() == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Access key and secret key are required for CUSTOM_SIGNATURE auth");
        }
    }

    private void validateTestAuthFields(String authType, PullTestRequest request) {
        if ("BASIC".equalsIgnoreCase(authType)
                && (request.username() == null || request.password() == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Username/password is invalid");
        }
        if ("API_KEY".equalsIgnoreCase(authType)
                && (request.apiKey() == null || request.apiKeyHeaderName() == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "API key and header name are required for API_KEY auth");
        }
        if ("BEARER_TOKEN".equalsIgnoreCase(authType) && request.bearerToken() == null) {
            throw new BusinessException("INVALID_CREDENTIALS", "Bearer token is required for BEARER_TOKEN auth");
        }
        if ("CUSTOM_SIGNATURE".equalsIgnoreCase(authType)
                && (request.signatureAccessKey() == null || request.signatureSecretKey() == null)) {
            throw new BusinessException("INVALID_CREDENTIALS", "Access key and secret key are required for CUSTOM_SIGNATURE auth");
        }
    }

    private Map<String, Object> buildConfigJson(AddPullConnectionRequest request) {
        Map<String, Object> configJson = new HashMap<>();
        configJson.put("endpointUrl", request.endpointUrl());
        configJson.put("authType", request.authenticationType());
        configJson.put("username", request.username());
        configJson.put("password", request.password());
        configJson.put("apiKey", request.apiKey());
        configJson.put("apiKeyHeaderName", request.apiKeyHeaderName());
        configJson.put("bearerToken", request.bearerToken());
        configJson.put("bearerTokenType", request.bearerTokenType());
        configJson.put("bearerTokenExpiry", request.bearerTokenExpiry());
        configJson.put("signatureAccessKey", request.signatureAccessKey());
        configJson.put("signatureSecretKey", request.signatureSecretKey());
        configJson.put("signatureAlgorithm", request.signatureAlgorithm());
        configJson.put("signatureSignedHeaders", request.signatureSignedHeaders());
        configJson.put("signatureIncludePayload", request.signatureIncludePayload());
        configJson.put("signatureTimestamp", request.signatureTimestamp());
        configJson.put("signatureNonce", request.signatureNonce());
        if (request.headers() != null) {
            configJson.put("headers", request.headers());
        }
        return configJson;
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

    private PullTestResponse executeHttpTest(String endpointUrl, String authType,
                                              String username, String password,
                                              String apiKey, String apiKeyHeaderName,
                                              String bearerToken,
                                              String signAccessKey, String signSecretKey,
                                              String signAlgorithm, String signSignedHeaders,
                                              boolean signIncludePayload,
                                              String signTimestamp, String signNonce,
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

            if ("API_KEY".equalsIgnoreCase(authType)
                    && apiKey != null && apiKeyHeaderName != null) {
                httpHeaders.set(apiKeyHeaderName, apiKey);
            }

            if ("BEARER_TOKEN".equalsIgnoreCase(authType)
                    && bearerToken != null) {
                httpHeaders.set(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken);
            }

            if ("CUSTOM_SIGNATURE".equalsIgnoreCase(authType)
                    && signAccessKey != null && signSecretKey != null) {
                String timestamp = signTimestamp != null ? signTimestamp : String.valueOf(Instant.now().getEpochSecond());
                String nonce = signNonce != null ? signNonce : UUID.randomUUID().toString().replace("-", "");
                String algo = signAlgorithm != null ? signAlgorithm : "HMAC-SHA256";

                String signature = computeSignature(signSecretKey, timestamp, nonce, algo, endpointUrl);
                String authHeader = "Signature keyId=\"" + signAccessKey + "\",algorithm=\"" + algo
                        + "\",timestamp=\"" + timestamp + "\",nonce=\"" + nonce
                        + "\",signature=\"" + signature + "\"";
                httpHeaders.set(HttpHeaders.AUTHORIZATION, authHeader);
                if (signTimestamp == null) httpHeaders.set("X-Signature-Timestamp", timestamp);
                if (signNonce == null) httpHeaders.set("X-Signature-Nonce", nonce);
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

    private String computeSignature(String secretKey, String timestamp, String nonce,
                                     String algorithm, String endpointUrl) {
        try {
            String message = timestamp + nonce + endpointUrl;
            String algo = switch (algorithm.toUpperCase()) {
                case "HMAC-SHA1" -> "HmacSHA1";
                case "HMAC-MD5" -> "HmacMD5";
                default -> "HmacSHA256";
            };
            Mac mac = Mac.getInstance(algo);
            SecretKeySpec keySpec = new SecretKeySpec(secretKey.getBytes(), algo);
            mac.init(keySpec);
            byte[] hmacBytes = mac.doFinal(message.getBytes());
            return Base64.getEncoder().encodeToString(hmacBytes);
        } catch (Exception ex) {
            log.warn("Failed to compute signature: {}", ex.getMessage());
            return "compute-error";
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
}

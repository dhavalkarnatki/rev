package com.pms.onboarding.service.impl;

import com.pms.onboarding.dto.request.AddPushConnectionRequest;
import com.pms.onboarding.dto.request.WebhookTestRequest;
import com.pms.onboarding.dto.response.AddPushConnectionResponse;
import com.pms.onboarding.dto.response.WebhookTestResponse;
import com.pms.onboarding.exception.BusinessException;
import com.pms.onboarding.exception.ResourceNotFoundException;
import com.pms.onboarding.model.ConnectionConfigEntity;
import com.pms.onboarding.repository.ConnectionConfigJpaRepository;
import com.pms.onboarding.service.OnboardingLookupService;
import com.pms.onboarding.service.PushConnectionService;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@AllArgsConstructor
public class PushConnectionServiceImpl implements PushConnectionService {

    private static final Logger log = LoggerFactory.getLogger(PushConnectionServiceImpl.class);
    private static final String DEFAULT_WEBHOOK_URL = "https://hooks.company.com/webhook/abc123";

    private final OnboardingLookupService onboardingLookup;
    private final ConnectionConfigJpaRepository connectionConfigRepository;

    @Override
    @Transactional
    public AddPushConnectionResponse addPushConnection(AddPushConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Saving push connection for onboardingId={}, webhookUrl={}", onboardingUuid, request.webhookUrl());

        if (connectionConfigRepository.findByOnboardingId(onboardingUuid).isPresent()) {
            throw new BusinessException("DUPLICATE_CONFIG", "A connection already exists for this onboarding");
        }

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("webhookUrl", request.webhookUrl());
        configJson.put("authType", request.authenticationType());
        if (request.headers() != null) configJson.put("headers", request.headers());
        configJson.put("apiKeyHeaderName", request.apiKeyHeaderName());
        configJson.put("apiKey", request.apiKey());
        configJson.put("hmacSecret", request.hmacSecret());
        configJson.put("oauthToken", request.oauthToken());
        if (request.sslConfig() != null) configJson.put("sslConfig", request.sslConfig());
        if (request.ipWhitelist() != null) configJson.put("ipWhitelist", request.ipWhitelist());
        configJson.put("samplePayload", request.samplePayload());
        configJson.put("connectionTimeout", request.connectionTimeout());

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setOnboardingId(onboardingUuid);
        config.setConnectionType("PUSH");
        config.setConnectionConfig(configJson);
        config.setStatus("CONFIGURED");
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        config = connectionConfigRepository.save(config);
        log.debug("Saved PUSH ConnectionConfigEntity id={}", config.getId());

        log.info("PUSH connection saved successfully for onboardingId={}", request.onboardingId());
        return new AddPushConnectionResponse(config.getId().toString(), request.onboardingId(), request.webhookUrl(), request.authenticationType(), "SUCCESS");
    }

    @Override
    @Transactional
    public AddPushConnectionResponse updatePushConnection(AddPushConnectionRequest request) {
        UUID onboardingUuid = onboardingLookup.requireUuid(request.onboardingId());
        log.info("Updating push connection for onboardingId={}, webhookUrl={}", onboardingUuid, request.webhookUrl());

        ConnectionConfigEntity config = connectionConfigRepository.findByOnboardingId(onboardingUuid)
                .orElseThrow(() -> new ResourceNotFoundException("ConnectionConfig", request.onboardingId()));

        Map<String, Object> configJson = new HashMap<>();
        configJson.put("webhookUrl", request.webhookUrl());
        configJson.put("authType", request.authenticationType());
        if (request.headers() != null) configJson.put("headers", request.headers());
        configJson.put("apiKeyHeaderName", request.apiKeyHeaderName());
        configJson.put("apiKey", request.apiKey());
        configJson.put("hmacSecret", request.hmacSecret());
        configJson.put("oauthToken", request.oauthToken());
        if (request.sslConfig() != null) configJson.put("sslConfig", request.sslConfig());
        if (request.ipWhitelist() != null) configJson.put("ipWhitelist", request.ipWhitelist());
        configJson.put("samplePayload", request.samplePayload());
        configJson.put("connectionTimeout", request.connectionTimeout());

        config.setConnectionConfig(configJson);
        config.setUpdatedAt(Instant.now());
        connectionConfigRepository.save(config);
        log.debug("Updated PUSH ConnectionConfigEntity id={}", config.getId());

        log.info("PUSH connection updated successfully for onboardingId={}", request.onboardingId());
        return new AddPushConnectionResponse(config.getId().toString(), request.onboardingId(), request.webhookUrl(), request.authenticationType(), "SUCCESS");
    }

    @Override
    public WebhookTestResponse testWebhook(WebhookTestRequest request) {
        String webhookUrl = DEFAULT_WEBHOOK_URL;

        long start = System.currentTimeMillis();
        return new WebhookTestResponse(webhookUrl, true, true, System.currentTimeMillis() - start);
    }
}

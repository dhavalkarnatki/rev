package com.pms.selfservice.service.connectivity;

import com.pms.selfservice.domain.dto.ConnectionTestResponse;
import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.model.ConnectionTestRequest;
import com.pms.selfservice.util.MaskingUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Tests API_PULL connectivity: validates URL, then issues a HEAD (or GET fallback) request
 * with the configured authentication headers.
 */
@Slf4j
@Component
public class ApiPullConnectivityTester implements ConnectivityTester {

    private final RestClient restClient;

    public ApiPullConnectivityTester(RestClient.Builder restClientBuilder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(15_000);
        this.restClient = restClientBuilder.requestFactory(factory).build();
    }

    @Override
    public ConnectivityMethod getSupportedMethod() {
        return ConnectivityMethod.API_PULL;
    }

    @Override
    public ConnectionTestResponse test(ConnectionTestRequest request) {
        List<String> diagnostics = new ArrayList<>();
        long start = System.currentTimeMillis();

        // 1. Validate URL
        if (!StringUtils.hasText(request.getEndpointUrl())) {
            return ConnectionTestResponse.failure(getSupportedMethod(),
                "Endpoint URL is required for API_PULL", "MISSING_URL", 0, diagnostics);
        }
        try {
            new URI(request.getEndpointUrl()).toURL();
        } catch (Exception e) {
            return ConnectionTestResponse.failure(getSupportedMethod(),
                "Invalid endpoint URL format", "INVALID_URL", 0, diagnostics);
        }
        diagnostics.add("URL format: valid");

        // 2. Build auth headers
        HttpHeaders headers = buildAuthHeaders(request, diagnostics);

        // 3. Attempt HEAD, fallback to GET
        try {
            var headResponse = restClient.method(HttpMethod.HEAD)
                .uri(request.getEndpointUrl())
                .headers(h -> h.addAll(headers))
                .retrieve()
                .toBodilessEntity();

            long latency = System.currentTimeMillis() - start;
            diagnostics.add("HTTP " + HttpMethod.HEAD + " → " + headResponse.getStatusCode());
            log.info("API_PULL test succeeded url={} status={} latencyMs={}",
                MaskingUtils.maskUrl(request.getEndpointUrl()), headResponse.getStatusCode(), latency);
            return ConnectionTestResponse.success(getSupportedMethod(),
                "Connection successful (HTTP " + headResponse.getStatusCode() + ")", latency, diagnostics);

        } catch (RestClientException e) {
            // Try GET as fallback for servers that do not support HEAD
            try {
                var getResponse = restClient.get()
                    .uri(request.getEndpointUrl())
                    .headers(h -> h.addAll(headers))
                    .retrieve()
                    .toBodilessEntity();

                long latency = System.currentTimeMillis() - start;
                diagnostics.add("HEAD not supported, fallback GET → " + getResponse.getStatusCode());
                log.info("API_PULL test (GET fallback) succeeded url={} latencyMs={}",
                    MaskingUtils.maskUrl(request.getEndpointUrl()), latency);
                return ConnectionTestResponse.success(getSupportedMethod(),
                    "Connection successful via GET (HTTP " + getResponse.getStatusCode() + ")", latency, diagnostics);

            } catch (RestClientException ge) {
                int status = extractStatus(ge);
                diagnostics.add("HTTP error: " + ge.getMessage());
                log.warn("API_PULL test failed url={} error={}", MaskingUtils.maskUrl(request.getEndpointUrl()),
                    MaskingUtils.sanitizeMessage(ge.getMessage()));
                return ConnectionTestResponse.failure(getSupportedMethod(),
                    "Connection failed: " + MaskingUtils.sanitizeMessage(ge.getMessage()),
                    "HTTP_ERROR", status, diagnostics);
            }
        }
    }

    private HttpHeaders buildAuthHeaders(ConnectionTestRequest req, List<String> diagnostics) {
        HttpHeaders headers = new HttpHeaders();
        if (req.getAuthMethod() == null) return headers;
        switch (req.getAuthMethod()) {
            case API_KEY -> {
                String headerName = StringUtils.hasText(req.getApiKeyHeader()) ? req.getApiKeyHeader() : "X-Api-Key";
                headers.set(headerName, req.getApiKey());
                diagnostics.add("Auth: API_KEY header=" + headerName);
            }
            case BASIC -> {
                headers.setBasicAuth(req.getUsername(), req.getPassword());
                diagnostics.add("Auth: BASIC user=" + req.getUsername());
            }
            case BEARER -> {
                headers.setBearerAuth(req.getBearerToken());
                diagnostics.add("Auth: BEARER");
            }
            case OAUTH2_CLIENT_CREDENTIALS -> {
                String token = resolveOAuthToken(req, diagnostics);
                if (token != null) {
                    headers.setBearerAuth(token);
                    diagnostics.add("Auth: OAUTH2 token obtained");
                }
            }
            default -> diagnostics.add("Auth: NONE");
        }
        return headers;
    }

    private String resolveOAuthToken(ConnectionTestRequest req, List<String> diagnostics) {
        if (!StringUtils.hasText(req.getOauthTokenUrl())) {
            diagnostics.add("OAuth2: token URL not provided — skipping token fetch");
            return null;
        }
        try {
            String body = "grant_type=client_credentials"
                + "&client_id=" + req.getOauthClientId()
                + "&client_secret=" + req.getOauthClientSecret()
                + (StringUtils.hasText(req.getOauthScope()) ? "&scope=" + req.getOauthScope() : "");

            @SuppressWarnings("unchecked")
            var tokenResponse = restClient.post()
                .uri(req.getOauthTokenUrl())
                .header(HttpHeaders.CONTENT_TYPE, "application/x-www-form-urlencoded")
                .body(body)
                .retrieve()
                .body(java.util.Map.class);

            if (tokenResponse != null && tokenResponse.containsKey("access_token")) {
                return (String) tokenResponse.get("access_token");
            }
        } catch (Exception e) {
            diagnostics.add("OAuth2 token fetch failed: " + MaskingUtils.sanitizeMessage(e.getMessage()));
        }
        return null;
    }

    private int extractStatus(RestClientException e) {
        String msg = e.getMessage();
        if (msg != null) {
            try {
                for (HttpStatus s : HttpStatus.values()) {
                    if (msg.contains(String.valueOf(s.value()))) return s.value();
                }
            } catch (Exception ignored) {}
        }
        return 0;
    }
}


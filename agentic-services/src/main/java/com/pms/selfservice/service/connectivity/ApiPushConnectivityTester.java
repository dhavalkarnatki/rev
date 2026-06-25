package com.pms.selfservice.service.connectivity;

import com.pms.selfservice.domain.dto.ConnectionTestResponse;
import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.model.ConnectionTestRequest;
import com.pms.selfservice.util.MaskingUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Tests API_PUSH connectivity by validating the callback/webhook endpoint.
 * Sends a lightweight OPTIONS or HEAD request to confirm the endpoint is reachable.
 */
@Slf4j
@Component
public class ApiPushConnectivityTester implements ConnectivityTester {

    private final RestClient restClient;

    public ApiPushConnectivityTester(RestClient.Builder restClientBuilder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(15_000);
        this.restClient = restClientBuilder.requestFactory(factory).build();
    }

    @Override
    public ConnectivityMethod getSupportedMethod() {
        return ConnectivityMethod.API_PUSH;
    }

    @Override
    public ConnectionTestResponse test(ConnectionTestRequest request) {
        List<String> diagnostics = new ArrayList<>();
        long start = System.currentTimeMillis();

        // Use callbackUrl if provided, fallback to endpointUrl
        String targetUrl = StringUtils.hasText(request.getEndpointUrl())
            ? request.getEndpointUrl()
            : null;

        if (!StringUtils.hasText(targetUrl)) {
            return ConnectionTestResponse.failure(getSupportedMethod(),
                "Endpoint URL is required for API_PUSH test", "MISSING_URL", 0, diagnostics);
        }

        try {
            new URI(targetUrl).toURL();
        } catch (Exception e) {
            return ConnectionTestResponse.failure(getSupportedMethod(),
                "Invalid endpoint URL format", "INVALID_URL", 0, diagnostics);
        }
        diagnostics.add("URL format: valid");

        HttpHeaders headers = new HttpHeaders();
        if (StringUtils.hasText(request.getBearerToken())) {
            headers.setBearerAuth(request.getBearerToken());
            diagnostics.add("Auth: BEARER");
        } else if (StringUtils.hasText(request.getApiKey())) {
            String headerName = StringUtils.hasText(request.getApiKeyHeader()) ? request.getApiKeyHeader() : "X-Api-Key";
            headers.set(headerName, request.getApiKey());
            diagnostics.add("Auth: API_KEY header=" + headerName);
        }

        try {
            var response = restClient.method(HttpMethod.OPTIONS)
                .uri(targetUrl)
                .headers(h -> h.addAll(headers))
                .retrieve()
                .toBodilessEntity();

            long latency = System.currentTimeMillis() - start;
            diagnostics.add("OPTIONS → " + response.getStatusCode());
            log.info("API_PUSH test succeeded url={} latencyMs={}", MaskingUtils.maskUrl(targetUrl), latency);
            return ConnectionTestResponse.success(getSupportedMethod(),
                "Push endpoint reachable (HTTP " + response.getStatusCode() + ")", latency, diagnostics);

        } catch (RestClientException e) {
            diagnostics.add("Error: " + MaskingUtils.sanitizeMessage(e.getMessage()));
            log.warn("API_PUSH test failed url={}", MaskingUtils.maskUrl(targetUrl));
            return ConnectionTestResponse.failure(getSupportedMethod(),
                "Push endpoint unreachable: " + MaskingUtils.sanitizeMessage(e.getMessage()),
                "HTTP_ERROR", 0, diagnostics);
        }
    }
}


package com.pms.selfservice.integration.jira;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.config.JiraProperties;
import com.pms.selfservice.domain.dto.JiraDraft;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Publishes Jira issues via the Jira REST API v2.
 * Uses HTTP Basic auth with email + API token.
 */
@Slf4j
public class JiraRestPublisher implements JiraPublisher {

    private static final String CREATE_ISSUE_PATH = "/rest/api/2/issue";

    private final JiraProperties props;
    private final ObjectMapper   objectMapper;
    private final RestClient     restClient;

    public JiraRestPublisher(JiraProperties props,
                              RestClient.Builder restClientBuilder,
                              ObjectMapper objectMapper) {
        this.props        = props;
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(15_000);

        String credentials = Base64.getEncoder().encodeToString(
            (props.getUsername() + ":" + props.getApiToken()).getBytes());

        this.restClient = restClientBuilder
            .baseUrl(props.getBaseUrl())
            .requestFactory(factory)
            .defaultHeader("Authorization", "Basic " + credentials)
            .defaultHeader("Accept", "application/json")
            .build();
    }

    @Override
    public Optional<JiraIssueResult> publish(JiraDraft draft) {
        try {
            Map<String, Object> body = buildRequestBody(draft);
            log.info("Creating Jira issue project={} summary={}", props.getProjectKey(), draft.summary());

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restClient.post()
                .uri(CREATE_ISSUE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);

            if (response == null) {
                log.warn("Jira issue creation returned null response");
                return Optional.empty();
            }

            String key  = (String) response.get("key");
            String id   = (String) response.get("id");
            String url  = props.getBaseUrl() + "/browse/" + key;

            log.info("Jira issue created key={} url={}", key, url);
            return Optional.of(new JiraIssueResult(key, url, id));

        } catch (RestClientException e) {
            log.error("Failed to create Jira issue: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private Map<String, Object> buildRequestBody(JiraDraft draft) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("project",   Map.of("key", props.getProjectKey()));
        fields.put("summary",   draft.summary());
        fields.put("description", draft.description());
        fields.put("issuetype", Map.of("name", props.getIssueType()));
        if (draft.priority() != null) {
            fields.put("priority", Map.of("name", draft.priority()));
        }
        return Map.of("fields", fields);
    }
}


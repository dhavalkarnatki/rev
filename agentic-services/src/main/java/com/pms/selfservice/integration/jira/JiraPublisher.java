package com.pms.selfservice.integration.jira;

import com.pms.selfservice.domain.dto.JiraDraft;

import java.util.Optional;

/**
 * Port for creating Jira issues.
 * Real implementation uses Jira REST API v2.
 * Stub implementation logs and returns a placeholder.
 */
public interface JiraPublisher {
    /**
     * Publishes a draft as a new Jira issue.
     *
     * @param draft the draft ticket content
     * @return the created Jira issue key (e.g. INT-123), or empty if unavailable
     */
    Optional<JiraIssueResult> publish(JiraDraft draft);

    record JiraIssueResult(String key, String url, String id) {}
}


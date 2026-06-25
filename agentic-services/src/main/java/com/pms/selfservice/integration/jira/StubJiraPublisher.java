package com.pms.selfservice.integration.jira;

import com.pms.selfservice.domain.dto.JiraDraft;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * Stub Jira publisher — logs the draft and returns a placeholder ticket key.
 * Used when Jira integration is disabled or misconfigured.
 */
@Slf4j
public class StubJiraPublisher implements JiraPublisher {

    @Override
    public Optional<JiraIssueResult> publish(JiraDraft draft) {
        log.info("[STUB] Jira ticket would be created — summary='{}' priority={}",
            draft.summary(), draft.priority());
        log.debug("[STUB] Jira description:\n{}", draft.description());
        // Return a fake placeholder so callers don't need to handle null
        return Optional.of(new JiraIssueResult("INT-STUB", "https://jira.example.com/browse/INT-STUB", "0"));
    }
}


package com.pms.selfservice.domain.dto;

/**
 * Draft Jira ticket fields generated for the onboarding request.
 */
public record JiraDraft(
        String summary,
        String description,
        String priority,
        String issueType
) {}


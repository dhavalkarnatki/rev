package com.pms.selfservice.domain.dto;

import com.pms.selfservice.domain.enums.PmsType;
import com.pms.selfservice.domain.enums.SubmissionStatus;

import java.time.Instant;
import java.util.List;

/**
 * Response returned after creating or retrieving an onboarding submission.
 */
public record SubmissionResponse(
        String submissionId,
        String propertyName,
        String propertyCode,
        PmsType pmsType,
        SubmissionStatus status,
        List<String> validationMessages,
        String jiraTicketKey,
        String jiraTicketUrl,
        String jiraStatus,
        List<String> nextSteps,
        Instant createdAt
) {}


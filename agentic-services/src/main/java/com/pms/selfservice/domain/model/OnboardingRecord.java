package com.pms.selfservice.domain.model;

import com.pms.selfservice.domain.enums.*;
import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.List;

/**
 * Immutable record of a submitted onboarding request stored in the repository.
 */
@Value
@Builder(toBuilder = true)
public class OnboardingRecord {
    String id;
    String propertyName;
    String propertyCode;
    String contactEmail;
    String contactPhone;
    PmsType pmsType;
    String pmsVersion;
    ConnectivityConfig connectivityConfig;
    SubmissionStatus status;
    String jiraTicketKey;
    String jiraTicketUrl;
    String notes;
    String sampleFileName;
    long sampleFileSizeBytes;
    Instant createdAt;
    Instant updatedAt;
}


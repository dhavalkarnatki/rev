package com.pms.selfservice.service;

import com.pms.selfservice.domain.dto.JiraDraft;
import com.pms.selfservice.domain.dto.SubmissionResponse;
import com.pms.selfservice.domain.enums.SubmissionStatus;
import com.pms.selfservice.domain.model.OnboardingRecord;
import com.pms.selfservice.domain.model.OnboardingSubmissionRequest;
import com.pms.selfservice.integration.jira.JiraPublisher;
import com.pms.selfservice.service.repository.SubmissionRepository;
import com.pms.selfservice.validation.OnboardingValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Handles creation and lifecycle management of onboarding submissions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OnboardingSubmissionService {

    private final SubmissionRepository  repository;
    private final OnboardingValidator   validator;
    private final JiraTicketService     jiraTicketService;

    /** Creates and persists a new submission, then drafts a Jira ticket. */
    public SubmissionResponse submit(OnboardingSubmissionRequest request, MultipartFile sampleFile) {
        String submissionId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        // Domain-level validation (beyond Bean Validation)
        List<String> validationMessages = validator.validate(request);

        // Determine initial status
        SubmissionStatus status = validationMessages.isEmpty()
            ? SubmissionStatus.VALIDATED
            : SubmissionStatus.DRAFT;

        // Build and save record
        OnboardingRecord record = OnboardingRecord.builder()
            .id(submissionId)
            .propertyName(request.getPropertyName())
            .propertyCode(request.getPropertyCode())
            .contactEmail(request.getContactEmail())
            .contactPhone(request.getContactPhone())
            .pmsType(request.getPmsType())
            .pmsVersion(request.getPmsVersion())
            .connectivityConfig(request.getConnectivityConfig())
            .status(status)
            .notes(request.getNotes())
            .sampleFileName(sampleFile != null && !sampleFile.isEmpty()
                ? sampleFile.getOriginalFilename() : null)
            .sampleFileSizeBytes(sampleFile != null ? sampleFile.getSize() : 0L)
            .createdAt(now)
            .updatedAt(now)
            .build();

        repository.save(record);
        log.info("Submission created id={} property={} pms={} status={}",
            submissionId, request.getPropertyName(), request.getPmsType(), status);

        // Publish Jira ticket (async-friendly but kept synchronous for simplicity)
        String jiraKey = null;
        String jiraUrl = null;
        String jiraStatus = "SKIPPED";

        if (status == SubmissionStatus.VALIDATED) {
            var jiraResult = jiraTicketService.createTicket(record);
            if (jiraResult.isPresent()) {
                jiraKey    = jiraResult.get().key();
                jiraUrl    = jiraResult.get().url();
                jiraStatus = "CREATED";
                record = record.toBuilder()
                    .jiraTicketKey(jiraKey).jiraTicketUrl(jiraUrl)
                    .status(SubmissionStatus.JIRA_CREATED).updatedAt(Instant.now())
                    .build();
                repository.save(record);
            } else {
                jiraStatus = "FAILED";
                record = record.toBuilder().status(SubmissionStatus.JIRA_FAILED)
                    .updatedAt(Instant.now()).build();
                repository.save(record);
            }
        }

        List<String> nextSteps = buildNextSteps(record.getStatus(), jiraKey);

        return new SubmissionResponse(
            submissionId, request.getPropertyName(), request.getPropertyCode(),
            request.getPmsType(), record.getStatus(),
            validationMessages, jiraKey, jiraUrl, jiraStatus, nextSteps, now
        );
    }

    public Optional<SubmissionResponse> findById(String id) {
        return repository.findById(id).map(this::toResponse);
    }

    public List<SubmissionResponse> findAll() {
        return repository.findAll().stream().map(this::toResponse).toList();
    }

    // ─────────────────────────────────────────────────────────────────────────

    private SubmissionResponse toResponse(OnboardingRecord r) {
        return new SubmissionResponse(
            r.getId(), r.getPropertyName(), r.getPropertyCode(), r.getPmsType(),
            r.getStatus(), List.of(), r.getJiraTicketKey(), r.getJiraTicketUrl(),
            r.getJiraTicketKey() != null ? "CREATED" : "N/A",
            buildNextSteps(r.getStatus(), r.getJiraTicketKey()), r.getCreatedAt()
        );
    }

    private List<String> buildNextSteps(SubmissionStatus status, String jiraKey) {
        return switch (status) {
            case VALIDATED, JIRA_CREATED -> List.of(
                jiraKey != null ? "Jira ticket created: " + jiraKey : "Review submission",
                "Run connection test via POST /api/onboarding/test-connection",
                "Upload sample file and run AI analysis via POST /api/onboarding/ai/analyze",
                "Onboarding team will review and schedule integration"
            );
            case DRAFT -> List.of(
                "Fix validation issues and re-submit",
                "Ensure all required connectivity fields are provided"
            );
            case JIRA_FAILED -> List.of(
                "Submission saved — Jira ticket creation failed",
                "Contact support or retry Jira integration",
                "Proceed with connection test while Jira is resolved"
            );
            default -> List.of("Contact support for status: " + status);
        };
    }
}


package com.pms.selfservice.service;

import com.pms.selfservice.domain.dto.JiraDraft;
import com.pms.selfservice.domain.model.OnboardingRecord;
import com.pms.selfservice.integration.jira.JiraPublisher;
import com.pms.selfservice.integration.jira.JiraPublisher.JiraIssueResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Encapsulates Jira ticket creation logic.
 * Builds a {@link JiraDraft} from the submission record and delegates to {@link JiraPublisher}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JiraTicketService {

    private final JiraPublisher jiraPublisher;

    public Optional<JiraIssueResult> createTicket(OnboardingRecord record) {
        JiraDraft draft = buildDraft(record);
        try {
            return jiraPublisher.publish(draft);
        } catch (Exception e) {
            log.error("JiraTicketService.createTicket failed submissionId={} error={}",
                record.getId(), e.getMessage());
            return Optional.empty();
        }
    }

    private JiraDraft buildDraft(OnboardingRecord record) {
        String summary = String.format("[Onboarding] %s — %s (%s)",
            record.getPropertyName(),
            record.getPmsType() != null ? record.getPmsType().getDisplayName() : "Unknown PMS",
            record.getConnectivityConfig() != null
                ? record.getConnectivityConfig().getMethod() : "TBD");

        String description = buildDescription(record);
        return new JiraDraft(summary, description, "Medium", "Task");
    }

    private String buildDescription(OnboardingRecord record) {
        StringBuilder sb = new StringBuilder();
        sb.append("PMS Onboarding Request\n\n");
        sb.append("Property     : ").append(record.getPropertyName()).append("\n");
        sb.append("Property Code: ").append(record.getPropertyCode()).append("\n");
        sb.append("Contact      : ").append(record.getContactEmail()).append("\n");
        sb.append("PMS Type     : ").append(record.getPmsType()).append("\n");
        sb.append("Submission ID: ").append(record.getId()).append("\n\n");

        if (record.getConnectivityConfig() != null) {
            var cfg = record.getConnectivityConfig();
            sb.append("Connectivity : ").append(cfg.getMethod()).append("\n");
            sb.append("Input Format : ").append(cfg.getInputFormat()).append("\n");
            sb.append("Data Types   : ").append(cfg.getDataTypes()).append("\n");
            sb.append("Frequency    : ").append(cfg.getFrequency()).append("\n");
        }

        if (record.getSampleFileName() != null) {
            sb.append("\nSample File  : ").append(record.getSampleFileName())
              .append(" (").append(record.getSampleFileSizeBytes()).append(" bytes)\n");
        }

        if (record.getNotes() != null && !record.getNotes().isBlank()) {
            sb.append("\nNotes:\n").append(record.getNotes()).append("\n");
        }

        sb.append("\nNext Steps:\n");
        sb.append("1. Review connectivity configuration\n");
        sb.append("2. Validate and map sample data fields\n");
        sb.append("3. Run integration test\n");
        sb.append("4. Sign-off and schedule go-live\n");

        return sb.toString();
    }
}


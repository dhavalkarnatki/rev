package com.pms.selfservice.service;

import com.pms.selfservice.domain.dto.SubmissionResponse;
import com.pms.selfservice.domain.enums.*;
import com.pms.selfservice.domain.model.ConnectivityConfig;
import com.pms.selfservice.domain.model.OnboardingSubmissionRequest;
import com.pms.selfservice.integration.jira.JiraPublisher;
import com.pms.selfservice.integration.jira.StubJiraPublisher;
import com.pms.selfservice.service.repository.InMemorySubmissionRepository;
import com.pms.selfservice.validation.OnboardingValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OnboardingSubmissionServiceTest {

    private OnboardingSubmissionService service;
    private InMemorySubmissionRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemorySubmissionRepository();
        JiraPublisher jiraPublisher = new StubJiraPublisher();
        JiraTicketService jiraTicketService = new JiraTicketService(jiraPublisher);
        service = new OnboardingSubmissionService(repository, new OnboardingValidator(), jiraTicketService);
    }

    @Test
    void submit_validRequest_createsSubmissionAndJiraTicket() {
        OnboardingSubmissionRequest req = buildValidRequest();
        SubmissionResponse resp = service.submit(req, null);

        assertThat(resp.submissionId()).isNotBlank();
        assertThat(resp.propertyName()).isEqualTo("Test Grand Hotel");
        assertThat(resp.pmsType()).isEqualTo(PmsType.MEWS);
        assertThat(resp.jiraTicketKey()).isEqualTo("INT-STUB");
        assertThat(resp.status()).isEqualTo(SubmissionStatus.JIRA_CREATED);
        assertThat(resp.nextSteps()).isNotEmpty();
    }

    @Test
    void submit_savedToRepository() {
        service.submit(buildValidRequest(), null);
        assertThat(repository.findAll()).hasSize(1);
    }

    @Test
    void submit_invalidPropertyCode_showsValidationMessage() {
        OnboardingSubmissionRequest req = buildValidRequest();
        req.setPropertyCode("has spaces in code");

        SubmissionResponse resp = service.submit(req, null);
        // Should still save but have validation messages
        assertThat(resp.validationMessages()).isNotEmpty();
        assertThat(resp.status()).isIn(SubmissionStatus.DRAFT, SubmissionStatus.JIRA_CREATED);
    }

    @Test
    void findById_returnsStoredSubmission() {
        SubmissionResponse created = service.submit(buildValidRequest(), null);
        var found = service.findById(created.submissionId());
        assertThat(found).isPresent();
        assertThat(found.get().submissionId()).isEqualTo(created.submissionId());
    }

    @Test
    void findAll_returnsAllSubmissions() {
        service.submit(buildValidRequest(), null);
        service.submit(buildValidRequest(), null);
        assertThat(service.findAll()).hasSize(2);
    }

    // ─────────────────────────────────────────────────────────────────────────

    private OnboardingSubmissionRequest buildValidRequest() {
        ConnectivityConfig cfg = ConnectivityConfig.builder()
            .method(ConnectivityMethod.API_PULL)
            .endpointUrl("https://api.mews.com/v1")
            .authMethod(AuthMethod.BEARER)
            .bearerToken("mytoken")
            .inputFormat(InputFormat.JSON)
            .dataTypes(List.of(DataType.RESERVATION, DataType.GUEST))
            .frequency(Frequency.DAILY)
            .build();

        return OnboardingSubmissionRequest.builder()
            .propertyName("Test Grand Hotel")
            .propertyCode("TGHOTEL01")
            .contactEmail("tech@testhotel.com")
            .pmsType(PmsType.MEWS)
            .pmsVersion("23.4")
            .connectivityConfig(cfg)
            .notes("Test submission")
            .build();
    }
}


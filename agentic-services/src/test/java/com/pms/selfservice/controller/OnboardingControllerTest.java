package com.pms.selfservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.config.FileUploadProperties;
import com.pms.selfservice.domain.dto.ConnectionTestResponse;
import com.pms.selfservice.domain.dto.SubmissionResponse;
import com.pms.selfservice.domain.enums.*;
import com.pms.selfservice.domain.model.ConnectionTestRequest;
import com.pms.selfservice.domain.model.ConnectivityConfig;
import com.pms.selfservice.domain.model.OnboardingSubmissionRequest;
import com.pms.selfservice.service.AiOnboardingAgentService;
import com.pms.selfservice.service.ConnectionTestService;
import com.pms.selfservice.service.OnboardingSubmissionService;
import com.pms.selfservice.service.XsltTransformService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OnboardingController.class)
@Import(FileUploadProperties.class)
class OnboardingControllerTest {

    @Autowired private MockMvc         mockMvc;
    @Autowired private ObjectMapper    objectMapper;

    @MockBean private OnboardingSubmissionService submissionService;
    @MockBean private ConnectionTestService       connectionTestService;
    @MockBean private AiOnboardingAgentService    aiAgentService;
    @MockBean private XsltTransformService        xsltTransformService;

    @Test
    void createSubmissionJson_validRequest_returns201() throws Exception {
        OnboardingSubmissionRequest req = buildRequest();

        SubmissionResponse mockResp = new SubmissionResponse(
            "abc-123", "Test Hotel", "TEST01", PmsType.MEWS,
            SubmissionStatus.JIRA_CREATED, List.of(),
            "INT-100", "http://jira/INT-100", "CREATED",
            List.of("Review submission"), Instant.now()
        );
        Mockito.when(submissionService.submit(any(), any())).thenReturn(mockResp);

        mockMvc.perform(post("/api/onboarding/submissions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.submissionId").value("abc-123"))
            .andExpect(jsonPath("$.data.jiraTicketKey").value("INT-100"));
    }

    @Test
    void createSubmission_missingPropertyName_returns400() throws Exception {
        OnboardingSubmissionRequest req = buildRequest();
        req.setPropertyName(null); // violates @NotBlank

        mockMvc.perform(post("/api/onboarding/submissions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void testConnection_success_returns200() throws Exception {
        ConnectionTestRequest req = ConnectionTestRequest.builder()
            .method(ConnectivityMethod.API_PULL)
            .endpointUrl("https://api.mews.com/v1")
            .authMethod(AuthMethod.BEARER)
            .bearerToken("token123")
            .build();

        Mockito.when(connectionTestService.test(any())).thenReturn(
            ConnectionTestResponse.success(ConnectivityMethod.API_PULL,
                "Connection successful", 120L, List.of("URL valid", "HTTP 200"))
        );

        mockMvc.perform(post("/api/onboarding/test-connection")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.connected").value(true))
            .andExpect(jsonPath("$.data.latencyMs").value(120));
    }

    @Test
    void testConnection_failure_returns502() throws Exception {
        ConnectionTestRequest req = ConnectionTestRequest.builder()
            .method(ConnectivityMethod.SFTP)
            .host("sftp.example.com").port(22)
            .authMethod(AuthMethod.PASSWORD)
            .username("user").password("pass")
            .build();

        Mockito.when(connectionTestService.test(any())).thenReturn(
            ConnectionTestResponse.failure(ConnectivityMethod.SFTP,
                "Connection refused", "SFTP_CONN_FAIL", 0, List.of("Auth failed"))
        );

        mockMvc.perform(post("/api/onboarding/test-connection")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isBadGateway())
            .andExpect(jsonPath("$.data.connected").value(false))
            .andExpect(jsonPath("$.data.errorCode").value("SFTP_CONN_FAIL"));
    }

    @Test
    void getSubmission_notFound_returns404() throws Exception {
        Mockito.when(submissionService.findById("missing")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/onboarding/submissions/missing"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.success").value(false));
    }

    // ─────────────────────────────────────────────────────────────────────────

    private OnboardingSubmissionRequest buildRequest() {
        ConnectivityConfig cfg = ConnectivityConfig.builder()
            .method(ConnectivityMethod.API_PULL)
            .endpointUrl("https://api.mews.com/v1")
            .authMethod(AuthMethod.BEARER)
            .bearerToken("tok")
            .inputFormat(InputFormat.JSON)
            .dataTypes(List.of(DataType.RESERVATION))
            .frequency(Frequency.DAILY)
            .build();

        return OnboardingSubmissionRequest.builder()
            .propertyName("Test Hotel")
            .propertyCode("TEST01")
            .contactEmail("test@hotel.com")
            .pmsType(PmsType.MEWS)
            .connectivityConfig(cfg)
            .build();
    }
}


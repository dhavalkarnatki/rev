package com.pms.onboarding.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.onboarding.dto.request.AddPullConnectionRequest;
import com.pms.onboarding.dto.response.AddPullConnectionResponse;
import com.pms.onboarding.service.FtpConnectionService;
import com.pms.onboarding.service.PullConnectionService;
import com.pms.onboarding.service.PushConnectionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ConnectionTestController.class)
class ConnectionTestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private FtpConnectionService ftpConnectionService;

    @MockitoBean
    private PullConnectionService pullConnectionService;

    @MockitoBean
    private PushConnectionService pushConnectionService;

    @Test
    void addPullConnection_ShouldReturn200_WhenValidRequest() throws Exception {
        var request = Map.of(
                "onboardingId", "ONB-1001",
                "endpointUrl", "https://api.com",
                "authenticationType", "BASIC",
                "username", "user",
                "password", "pass",
                "connectionTimeout", 30
        );
        var response = new AddPullConnectionResponse(
                UUID.randomUUID().toString(), "ONB-1001",
                "https://api.com", "BASIC", "CONFIGURED");

        when(pullConnectionService.addPullConnection(any(AddPullConnectionRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/onboardings/pull/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.onboardingId").value("ONB-1001"))
                .andExpect(jsonPath("$.data.authenticationType").value("BASIC"))
                .andExpect(jsonPath("$.data.status").value("CONFIGURED"));
    }

    @Test
    void addPullConnection_ShouldReturn400_WhenMissingRequiredFields() throws Exception {
        var request = Map.of(
                "endpointUrl", "https://api.com",
                "authenticationType", "BASIC",
                "connectionTimeout", 30
        );

        mockMvc.perform(post("/api/v1/onboardings/pull/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addPullConnection_ShouldReturn200_WhenBasicAuthMissingCredentials() throws Exception {
        var request = Map.of(
                "onboardingId", "ONB-1001",
                "endpointUrl", "https://api.com",
                "authenticationType", "BASIC",
                "connectionTimeout", 30
        );
        var response = new AddPullConnectionResponse(
                UUID.randomUUID().toString(), "ONB-1001",
                "https://api.com", "BASIC", "CONFIGURED");

        when(pullConnectionService.addPullConnection(any(AddPullConnectionRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/onboardings/pull/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void testPullConnectionByOnboarding_ShouldReturn200_WhenValidId() throws Exception {
        var response = new com.pms.onboarding.dto.response.PullTestResponse("SUCCESS", 150L, 200, 50, null);

        when(pullConnectionService.testPullConnectionByOnboarding(eq("ONB-1001"))).thenReturn(response);

        mockMvc.perform(post("/api/v1/onboardings/ONB-1001/pull/test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.connectionStatus").value("SUCCESS"))
                .andExpect(jsonPath("$.data.responseTimeMs").value(150));
    }

    @Test
    void testPullConnectionByOnboarding_ShouldReturn404_WhenOnboardingNotFound() throws Exception {
        when(pullConnectionService.testPullConnectionByOnboarding(eq("NONEXISTENT")))
                .thenThrow(new com.pms.onboarding.exception.ResourceNotFoundException("Onboarding", "NONEXISTENT"));

        mockMvc.perform(post("/api/v1/onboardings/NONEXISTENT/pull/test"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    @Test
    void testPullConnectionByOnboarding_ShouldReturn404_WhenConnectionConfigMissing() throws Exception {
        when(pullConnectionService.testPullConnectionByOnboarding(eq("ONB-2000")))
                .thenThrow(new com.pms.onboarding.exception.ResourceNotFoundException("ConnectionConfig", "ONB-2000"));

        mockMvc.perform(post("/api/v1/onboardings/ONB-2000/pull/test"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }
}

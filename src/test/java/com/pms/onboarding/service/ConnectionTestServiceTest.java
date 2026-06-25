package com.pms.onboarding.service;

import com.pms.onboarding.dto.request.PullTestRequest;
import com.pms.onboarding.dto.response.PullTestResponse;
import com.pms.onboarding.exception.BusinessException;
import com.pms.onboarding.exception.ResourceNotFoundException;
import com.pms.onboarding.model.ConnectionConfigEntity;
import com.pms.onboarding.repository.ConnectionConfigJpaRepository;
import com.pms.onboarding.service.impl.PullConnectionServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(MockitoExtension.class)
class ConnectionTestServiceTest {

    @Mock
    private OnboardingLookupService onboardingLookup;

    @Mock
    private ConnectionConfigJpaRepository connectionConfigRepository;

    private RestTemplate restTemplate;

    private MockRestServiceServer mockServer;

    private PullConnectionService service;

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate();
        mockServer = MockRestServiceServer.bindTo(restTemplate).build();
        service = new PullConnectionServiceImpl(
                onboardingLookup, connectionConfigRepository, restTemplate
        );
    }

    @AfterEach
    void tearDown() {
        mockServer.verify();
    }

    private PullTestRequest basicReq(String url, String authType, String user, String pass) {
        return new PullTestRequest(url, authType, user, pass, null, null, null, null, null, null, null, null, null, null, null, null, null, 30);
    }

    @Test
    void testPullConnection_WithValidBasicAuth_ShouldReturnSuccess() {
        var request = basicReq("https://api.com", "BASIC", "user", "pass");

        mockServer.expect(requestTo("https://api.com"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"data\":[]}", MediaType.APPLICATION_JSON));

        PullTestResponse response = service.testPullConnection(request);

        assertEquals("SUCCESS", response.connectionStatus());
        assertEquals(200, response.httpStatus());
        assertTrue(response.sampleRecordCount() > 0);
        assertTrue(response.responseTimeMs() >= 0);
    }

    @Test
    void testPullConnection_WithBasicAuthMissingUsername_ShouldThrow() {
        var request = basicReq("https://api.com", "BASIC", null, "pass");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.testPullConnection(request));
        assertEquals("INVALID_CREDENTIALS", ex.getErrorCode());
    }

    @Test
    void testPullConnection_WithBasicAuthMissingPassword_ShouldThrow() {
        var request = basicReq("https://api.com", "BASIC", "user", null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.testPullConnection(request));
        assertEquals("INVALID_CREDENTIALS", ex.getErrorCode());
    }

    @Test
    void testPullConnection_WithNonBasicAuth_ShouldNotValidateCredentials() {
        var request = basicReq("https://api.com", "OAUTH", null, null);

        mockServer.expect(requestTo("https://api.com"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        PullTestResponse response = service.testPullConnection(request);

        assertEquals("SUCCESS", response.connectionStatus());
    }

    @Test
    void testPullConnection_WithNullAuthType_ShouldNotValidateCredentials() {
        var request = basicReq("https://api.com", null, null, null);

        mockServer.expect(requestTo("https://api.com"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        PullTestResponse response = service.testPullConnection(request);

        assertEquals("SUCCESS", response.connectionStatus());
    }

    @Test
    void testPullConnectionByOnboarding_ShouldFetchConfigAndReturnSuccess() {
        UUID onboardingId = UUID.randomUUID();
        UUID configId = UUID.randomUUID();
        String url = "https://vendor-api.com/reservations";

        when(onboardingLookup.requireUuid("ONB-1001")).thenReturn(onboardingId);

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setId(configId);
        config.setOnboardingId(onboardingId);
        config.setConnectionType("API");
        config.setConnectionConfig(Map.of(
                "endpointUrl", url,
                "authType", "BASIC",
                "username", "admin",
                "password", "encrypted-secret"
        ));
        when(connectionConfigRepository.findByOnboardingId(onboardingId)).thenReturn(Optional.of(config));

        mockServer.expect(requestTo(url))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"data\":[]}", MediaType.APPLICATION_JSON));

        PullTestResponse response = service.testPullConnectionByOnboarding("ONB-1001");

        assertEquals("SUCCESS", response.connectionStatus());
        assertEquals(200, response.httpStatus());
        assertTrue(response.responseTimeMs() >= 0);
        verify(connectionConfigRepository).findByOnboardingId(onboardingId);
    }

    @Test
    void testPullConnectionByOnboarding_ShouldThrow_WhenOnboardingNotFound() {
        when(onboardingLookup.requireUuid("INVALID"))
                .thenThrow(new ResourceNotFoundException("Onboarding", "INVALID"));

        assertThrows(ResourceNotFoundException.class,
                () -> service.testPullConnectionByOnboarding("INVALID"));
    }

    @Test
    void testPullConnectionByOnboarding_ShouldThrow_WhenConnectionConfigMissing() {
        UUID onboardingId = UUID.randomUUID();
        when(onboardingLookup.requireUuid("ONB-1001")).thenReturn(onboardingId);
        when(connectionConfigRepository.findByOnboardingId(onboardingId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.testPullConnectionByOnboarding("ONB-1001"));
    }

    @Test
    void testPullConnectionByOnboarding_ShouldThrow_WhenConfigMissing() {
        UUID onboardingId = UUID.randomUUID();
        UUID configId = UUID.randomUUID();

        when(onboardingLookup.requireUuid("ONB-1001")).thenReturn(onboardingId);

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setId(configId);
        config.setOnboardingId(onboardingId);
        config.setConnectionConfig(null);
        when(connectionConfigRepository.findByOnboardingId(onboardingId)).thenReturn(Optional.of(config));

        assertThrows(BusinessException.class,
                () -> service.testPullConnectionByOnboarding("ONB-1001"));
    }

    @Test
    void testPullConnectionByOnboarding_ShouldThrow_WhenStoredCredentialsInvalid() {
        UUID onboardingId = UUID.randomUUID();
        UUID configId = UUID.randomUUID();

        when(onboardingLookup.requireUuid("ONB-1001")).thenReturn(onboardingId);

        Map<String, Object> cfg = new HashMap<>();
        cfg.put("endpointUrl", "https://api.com");
        cfg.put("authType", "BASIC");
        cfg.put("username", null);
        cfg.put("password", null);

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setId(configId);
        config.setOnboardingId(onboardingId);
        config.setConnectionConfig(cfg);
        when(connectionConfigRepository.findByOnboardingId(onboardingId)).thenReturn(Optional.of(config));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.testPullConnectionByOnboarding("ONB-1001"));
        assertEquals("INVALID_CREDENTIALS", ex.getErrorCode());
    }
}

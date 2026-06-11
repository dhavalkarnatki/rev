package com.pms.onboarding.service;

import com.pms.onboarding.dto.request.PullTestRequest;
import com.pms.onboarding.dto.response.PullTestResponse;
import com.pms.onboarding.exception.BusinessException;
import com.pms.onboarding.exception.ResourceNotFoundException;
import com.pms.onboarding.model.ApiConnectionEntity;
import com.pms.onboarding.model.ConnectionConfigEntity;
import com.pms.onboarding.repository.ApiConnectionJpaRepository;
import com.pms.onboarding.repository.ConnectionConfigJpaRepository;
import com.pms.onboarding.repository.WebhookConfigJpaRepository;
import com.pms.onboarding.service.impl.ConnectionTestServiceImpl;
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

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(MockitoExtension.class)
class ConnectionTestServiceTest {

    @Mock
    private OnboardingLookupService onboardingLookup;

    @Mock
    private WebhookConfigJpaRepository webhookConfigRepository;

    @Mock
    private ConnectionConfigJpaRepository connectionConfigRepository;

    @Mock
    private ApiConnectionJpaRepository apiConnectionRepository;

    private RestTemplate restTemplate;

    private MockRestServiceServer mockServer;

    private ConnectionTestService service;

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate();
        mockServer = MockRestServiceServer.bindTo(restTemplate).build();
        service = new ConnectionTestServiceImpl(
                onboardingLookup, webhookConfigRepository,
                connectionConfigRepository, apiConnectionRepository,
                restTemplate
        );
    }

    @AfterEach
    void tearDown() {
        mockServer.verify();
    }

    @Test
    void testPullConnection_WithValidBasicAuth_ShouldReturnSuccess() {
        var request = new PullTestRequest("https://api.com", "BASIC", "user", "pass", null, 30);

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
        var request = new PullTestRequest("https://api.com", "BASIC", null, "pass", null, 30);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.testPullConnection(request));
        assertEquals("INVALID_CREDENTIALS", ex.getErrorCode());
    }

    @Test
    void testPullConnection_WithBasicAuthMissingPassword_ShouldThrow() {
        var request = new PullTestRequest("https://api.com", "BASIC", "user", null, null, 30);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.testPullConnection(request));
        assertEquals("INVALID_CREDENTIALS", ex.getErrorCode());
    }

    @Test
    void testPullConnection_WithNonBasicAuth_ShouldNotValidateCredentials() {
        var request = new PullTestRequest("https://api.com", "OAUTH", null, null, null, 30);

        mockServer.expect(requestTo("https://api.com"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        PullTestResponse response = service.testPullConnection(request);

        assertEquals("SUCCESS", response.connectionStatus());
    }

    @Test
    void testPullConnection_WithNullAuthType_ShouldNotValidateCredentials() {
        var request = new PullTestRequest("https://api.com", null, null, null, null, 30);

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
        config.setAuthType("BASIC");
        config.setEndpointUrl(url);
        when(connectionConfigRepository.findByOnboardingId(onboardingId)).thenReturn(Optional.of(config));

        ApiConnectionEntity api = new ApiConnectionEntity();
        api.setId(UUID.randomUUID());
        api.setConnectionId(configId);
        api.setUsername("admin");
        api.setEncryptedPassword("encrypted-secret");
        when(apiConnectionRepository.findByConnectionId(configId)).thenReturn(Optional.of(api));

        mockServer.expect(requestTo(url))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"data\":[]}", MediaType.APPLICATION_JSON));

        PullTestResponse response = service.testPullConnectionByOnboarding("ONB-1001");

        assertEquals("SUCCESS", response.connectionStatus());
        assertEquals(200, response.httpStatus());
        assertTrue(response.responseTimeMs() >= 0);
        verify(connectionConfigRepository).findByOnboardingId(onboardingId);
        verify(apiConnectionRepository).findByConnectionId(configId);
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
    void testPullConnectionByOnboarding_ShouldThrow_WhenApiConnectionMissing() {
        UUID onboardingId = UUID.randomUUID();
        UUID configId = UUID.randomUUID();

        when(onboardingLookup.requireUuid("ONB-1001")).thenReturn(onboardingId);

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setId(configId);
        config.setOnboardingId(onboardingId);
        config.setAuthType("BASIC");
        when(connectionConfigRepository.findByOnboardingId(onboardingId)).thenReturn(Optional.of(config));

        when(apiConnectionRepository.findByConnectionId(configId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.testPullConnectionByOnboarding("ONB-1001"));
    }

    @Test
    void testPullConnectionByOnboarding_ShouldThrow_WhenStoredCredentialsInvalid() {
        UUID onboardingId = UUID.randomUUID();
        UUID configId = UUID.randomUUID();

        when(onboardingLookup.requireUuid("ONB-1001")).thenReturn(onboardingId);

        ConnectionConfigEntity config = new ConnectionConfigEntity();
        config.setId(configId);
        config.setOnboardingId(onboardingId);
        config.setAuthType("BASIC");
        when(connectionConfigRepository.findByOnboardingId(onboardingId)).thenReturn(Optional.of(config));

        ApiConnectionEntity api = new ApiConnectionEntity();
        api.setId(UUID.randomUUID());
        api.setConnectionId(configId);
        api.setUsername(null);
        api.setEncryptedPassword(null);
        when(apiConnectionRepository.findByConnectionId(configId)).thenReturn(Optional.of(api));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.testPullConnectionByOnboarding("ONB-1001"));
        assertEquals("INVALID_CREDENTIALS", ex.getErrorCode());
    }
}

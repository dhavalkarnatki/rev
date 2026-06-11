// package com.pms.onboarding.integration;

// import com.pms.onboarding.dto.ApiResponse;
// import com.pms.onboarding.dto.request.AddPullConnectionRequest;
// import com.pms.onboarding.dto.request.CreateOnboardingRequest;
// import com.pms.onboarding.dto.response.AddPullConnectionResponse;
// import com.pms.onboarding.dto.response.CreateOnboardingResponse;
// import com.pms.onboarding.dto.response.PullTestResponse;
// import org.junit.jupiter.api.BeforeEach;
// import org.junit.jupiter.api.Test;
// import org.springframework.beans.factory.annotation.Autowired;
// import org.springframework.boot.test.context.SpringBootTest;
// import org.springframework.boot.test.web.client.TestRestTemplate;
// import org.springframework.core.ParameterizedTypeReference;
// import org.springframework.http.HttpMethod;
// import org.springframework.http.HttpStatusCode;
// import org.springframework.http.MediaType;
// import org.springframework.http.RequestEntity;
// import org.springframework.http.ResponseEntity;
// import org.springframework.test.web.client.MockRestServiceServer;
// import org.springframework.web.client.RestTemplate;

// import java.net.URI;
// import java.time.LocalDate;
// import java.util.Map;

// import static org.junit.jupiter.api.Assertions.*;
// import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
// import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
// import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
// class PullConnectionIntegrationTest {

//     @Autowired
//     private TestRestTemplate restTemplate;

//     @Autowired
//     private RestTemplate httpRestTemplate;

//     private MockRestServiceServer mockServer;

//     private String validOnboardingCode;

//     @BeforeEach
//     void setUp() {
//         validOnboardingCode = createOnboardingCode();
//         mockServer = MockRestServiceServer.bindTo(httpRestTemplate).build();
//     }

//     private String createOnboardingCode() {
//         var createRequest = new CreateOnboardingRequest(
//                 "Test Hotel", "Oracle PMS", "user-1", LocalDate.of(2026, 7, 1), null);

//         ResponseEntity<ApiResponse<CreateOnboardingResponse>> createResponse = restTemplate.exchange(
//                 RequestEntity.post(URI.create("/api/v1/onboardings")).body(createRequest),
//                 new ParameterizedTypeReference<ApiResponse<CreateOnboardingResponse>>() {});

//         return createResponse.getBody().data().onboardingId();
//     }

//     @Test
//     void addPullConnection_WithValidRequest_ShouldReturn200AndSuccessResponse() {
//         var request = new AddPullConnectionRequest(
//                 validOnboardingCode,
//                 "https://vendor-api.com/reservations",
//                 "BASIC",
//                 "admin",
//                 "secret",
//                 null,
//                 30
//         );

//         ResponseEntity<ApiResponse<AddPullConnectionResponse>> response = restTemplate.exchange(
//                 RequestEntity.post(URI.create("/api/v1/onboardings/pull/add")).body(request),
//                 new ParameterizedTypeReference<ApiResponse<AddPullConnectionResponse>>() {});

//         assertEquals(HttpStatusCode.valueOf(200), response.getStatusCode());
//         assertNotNull(response.getBody());
//         assertTrue(response.getBody().success());
//         assertNotNull(response.getBody().data());
//         assertEquals(validOnboardingCode, response.getBody().data().onboardingId());
//         assertNotNull(response.getBody().data().connectionId());
//         assertEquals("CONFIGURED", response.getBody().data().status());
//     }

//     @Test
//     void addPullConnection_WithMissingRequiredFields_ShouldReturn400() {
//         var request = new AddPullConnectionRequest(null, null, null, null, null, null, null);

//         ResponseEntity<ApiResponse<Void>> response = restTemplate.exchange(
//                 RequestEntity.post(URI.create("/api/v1/onboardings/pull/add")).body(request),
//                 new ParameterizedTypeReference<ApiResponse<Void>>() {});

//         assertEquals(HttpStatusCode.valueOf(400), response.getStatusCode());
//         assertNotNull(response.getBody());
//         assertFalse(response.getBody().success());
//     }

//     @Test
//     void addPullConnection_WithNonBasicAuth_ShouldSaveSuccessfully() {
//         var request = new AddPullConnectionRequest(
//                 validOnboardingCode,
//                 "https://vendor-api.com/oauth",
//                 "OAUTH2",
//                 null,
//                 null,
//                 null,
//                 30
//         );

//         ResponseEntity<ApiResponse<AddPullConnectionResponse>> response = restTemplate.exchange(
//                 RequestEntity.post(URI.create("/api/v1/onboardings/pull/add")).body(request),
//                 new ParameterizedTypeReference<ApiResponse<AddPullConnectionResponse>>() {});

//         assertEquals(HttpStatusCode.valueOf(200), response.getStatusCode());
//         assertNotNull(response.getBody());
//         assertTrue(response.getBody().success());
//         assertNotNull(response.getBody().data());
//         assertEquals("OAUTH2", response.getBody().data().authenticationType());
//         assertEquals("CONFIGURED", response.getBody().data().status());
//     }

//     @Test
//     void testPullConnectionByOnboarding_WithNonExistentId_ShouldReturn404() {
//         ResponseEntity<ApiResponse<Void>> response = restTemplate.exchange(
//                 RequestEntity.post(URI.create("/api/v1/onboardings/NONEXISTENT/pull/test")).body(null),
//                 new ParameterizedTypeReference<ApiResponse<Void>>() {});

//         assertEquals(HttpStatusCode.valueOf(404), response.getStatusCode());
//         assertNotNull(response.getBody());
//         assertFalse(response.getBody().success());
//         assertEquals("NOT_FOUND", response.getBody().errorCode());
//     }

//     @Test
//     void testPullConnectionByOnboarding_WithValidSetup_ShouldReturn200() {
//         String code = createOnboardingCode();

//         var addRequest = new AddPullConnectionRequest(
//                 code, "https://api.com/reservations", "BASIC", "admin", "secret", null, 30);
//         restTemplate.exchange(
//                 RequestEntity.post(URI.create("/api/v1/onboardings/pull/add")).body(addRequest),
//                 new ParameterizedTypeReference<ApiResponse<AddPullConnectionResponse>>() {});

//         mockServer.expect(requestTo("https://api.com/reservations"))
//                 .andExpect(method(HttpMethod.GET))
//                 .andRespond(withSuccess("{\"data\":[]}", MediaType.APPLICATION_JSON));

//         ResponseEntity<ApiResponse<PullTestResponse>> response = restTemplate.exchange(
//                 RequestEntity.post(URI.create("/api/v1/onboardings/" + code + "/pull/test")).body(null),
//                 new ParameterizedTypeReference<ApiResponse<PullTestResponse>>() {});

//         assertEquals(HttpStatusCode.valueOf(200), response.getStatusCode());
//         assertNotNull(response.getBody());
//         assertTrue(response.getBody().success());
//         assertNotNull(response.getBody().data());
//         assertEquals("SUCCESS", response.getBody().data().connectionStatus());
//         assertEquals(200, response.getBody().data().httpStatus());
//         assertTrue(response.getBody().data().responseTimeMs() >= 0);
//         assertTrue(response.getBody().data().sampleRecordCount() > 0);
//         mockServer.verify();
//     }

//     @Test
//     void testPullConnectionByOnboarding_WhenConnectionConfigMissing_ShouldReturn404() {
//         String code = createOnboardingCode();

//         ResponseEntity<ApiResponse<Void>> response = restTemplate.exchange(
//                 RequestEntity.post(URI.create("/api/v1/onboardings/" + code + "/pull/test")).body(null),
//                 new ParameterizedTypeReference<ApiResponse<Void>>() {});

//         assertEquals(HttpStatusCode.valueOf(404), response.getStatusCode());
//         assertNotNull(response.getBody());
//         assertFalse(response.getBody().success());
//         assertEquals("NOT_FOUND", response.getBody().errorCode());
//     }

//     @Test
//     void addPullConnection_ShouldReturnConsistentResponseStructure() {
//         var request = new AddPullConnectionRequest(
//                 validOnboardingCode,
//                 "https://api.test.com/endpoint",
//                 "BASIC",
//                 "testuser",
//                 "testpass",
//                 Map.of("x-api-key", "abc123"),
//                 15
//         );

//         ResponseEntity<ApiResponse<AddPullConnectionResponse>> response = restTemplate.exchange(
//                 RequestEntity.post(URI.create("/api/v1/onboardings/pull/add")).body(request),
//                 new ParameterizedTypeReference<ApiResponse<AddPullConnectionResponse>>() {});

//         assertEquals(HttpStatusCode.valueOf(200), response.getStatusCode());
//         assertNotNull(response.getBody());
//         assertTrue(response.getBody().success());
//         assertNotNull(response.getBody().data());
//         assertNotNull(response.getBody().data().connectionId());
//         assertNotNull(response.getBody().data().onboardingId());
//         assertNotNull(response.getBody().data().endpointUrl());
//         assertNotNull(response.getBody().data().authenticationType());
//         assertNotNull(response.getBody().data().status());
//     }
// }

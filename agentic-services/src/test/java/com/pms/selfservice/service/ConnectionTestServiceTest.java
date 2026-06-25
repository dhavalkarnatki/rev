package com.pms.selfservice.service;

import com.pms.selfservice.domain.dto.ConnectionTestResponse;
import com.pms.selfservice.domain.enums.AuthMethod;
import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.model.ConnectionTestRequest;
import com.pms.selfservice.service.connectivity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectionTestServiceTest {

    private ConnectionTestService service;

    @BeforeEach
    void setUp() {
        // Use stub testers (real ones make network calls)
        ConnectivityTester stubApiPull = new ConnectivityTester() {
            @Override public ConnectivityMethod getSupportedMethod() { return ConnectivityMethod.API_PULL; }
            @Override public ConnectionTestResponse test(ConnectionTestRequest r) {
                return ConnectionTestResponse.success(ConnectivityMethod.API_PULL, "Stub OK", 10L, List.of());
            }
        };
        ConnectivityTester stubApiPush = new ConnectivityTester() {
            @Override public ConnectivityMethod getSupportedMethod() { return ConnectivityMethod.API_PUSH; }
            @Override public ConnectionTestResponse test(ConnectionTestRequest r) {
                return ConnectionTestResponse.success(ConnectivityMethod.API_PUSH, "Stub OK", 10L, List.of());
            }
        };
        ConnectivityTester stubSftp = new ConnectivityTester() {
            @Override public ConnectivityMethod getSupportedMethod() { return ConnectivityMethod.SFTP; }
            @Override public ConnectionTestResponse test(ConnectionTestRequest r) {
                if (r.getHost() == null) {
                    return ConnectionTestResponse.failure(ConnectivityMethod.SFTP,
                        "Host required", "SFTP_MISSING_HOST", 0, List.of());
                }
                return ConnectionTestResponse.success(ConnectivityMethod.SFTP, "Stub OK", 50L, List.of());
            }
        };

        ConnectivityTesterRegistry registry = new ConnectivityTesterRegistry(
            List.of(stubApiPull, stubApiPush, stubSftp));
        service = new ConnectionTestService(registry);
    }

    @Test
    void test_apiPull_returns_success() {
        ConnectionTestRequest req = ConnectionTestRequest.builder()
            .method(ConnectivityMethod.API_PULL)
            .endpointUrl("https://api.example.com")
            .authMethod(AuthMethod.BEARER)
            .bearerToken("tok")
            .build();

        ConnectionTestResponse resp = service.test(req);
        assertThat(resp.connected()).isTrue();
        assertThat(resp.method()).isEqualTo(ConnectivityMethod.API_PULL);
    }

    @Test
    void test_sftp_missing_host_returns_failure() {
        ConnectionTestRequest req = ConnectionTestRequest.builder()
            .method(ConnectivityMethod.SFTP)
            .authMethod(AuthMethod.PASSWORD)
            .username("user").password("pass")
            .build();

        ConnectionTestResponse resp = service.test(req);
        assertThat(resp.connected()).isFalse();
        assertThat(resp.errorCode()).isEqualTo("SFTP_MISSING_HOST");
    }

    @Test
    void test_missingMethod_returns_failure() {
        ConnectionTestRequest req = ConnectionTestRequest.builder()
            .authMethod(AuthMethod.NONE)
            .build(); // no method

        ConnectionTestResponse resp = service.test(req);
        assertThat(resp.connected()).isFalse();
        assertThat(resp.errorCode()).isEqualTo("MISSING_METHOD");
    }
}


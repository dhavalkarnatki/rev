package com.pms.selfservice.service;

import com.pms.selfservice.domain.dto.ConnectionTestResponse;
import com.pms.selfservice.domain.model.ConnectionTestRequest;
import com.pms.selfservice.service.connectivity.ConnectivityTesterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Routes connection test requests to the correct {@link com.pms.selfservice.service.connectivity.ConnectivityTester}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConnectionTestService {

    private final ConnectivityTesterRegistry testerRegistry;

    public ConnectionTestResponse test(ConnectionTestRequest request) {
        if (request.getMethod() == null) {
            return ConnectionTestResponse.failure(null,
                "Connectivity method must be specified", "MISSING_METHOD", 0, java.util.List.of());
        }

        log.info("Connection test start method={} host/url={}",
            request.getMethod(),
            request.getEndpointUrl() != null ? request.getEndpointUrl() : request.getHost());

        var tester = testerRegistry.getFor(request.getMethod());
        ConnectionTestResponse response = tester.test(request);

        log.info("Connection test complete method={} connected={} latencyMs={}",
            request.getMethod(), response.connected(), response.latencyMs());

        return response;
    }
}


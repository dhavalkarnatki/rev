package com.pms.selfservice.service.connectivity;

import com.pms.selfservice.domain.dto.ConnectionTestResponse;
import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.model.ConnectionTestRequest;

/**
 * Strategy contract for testing a specific connectivity method.
 */
public interface ConnectivityTester {
    ConnectivityMethod getSupportedMethod();
    ConnectionTestResponse test(ConnectionTestRequest request);
}


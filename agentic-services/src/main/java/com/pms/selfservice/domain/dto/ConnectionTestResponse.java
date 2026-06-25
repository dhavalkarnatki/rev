package com.pms.selfservice.domain.dto;

import com.pms.selfservice.domain.enums.ConnectivityMethod;

import java.util.List;

/**
 * Result of a live connectivity test.
 */
public record ConnectionTestResponse(
        boolean connected,
        ConnectivityMethod method,
        String message,
        String errorCode,
        int httpStatusCode,
        long latencyMs,
        List<String> diagnostics
) {
    public static ConnectionTestResponse success(ConnectivityMethod method, String message, long latencyMs,
                                                  List<String> diagnostics) {
        return new ConnectionTestResponse(true, method, message, null, 0, latencyMs, diagnostics);
    }

    public static ConnectionTestResponse failure(ConnectivityMethod method, String message, String errorCode,
                                                   int httpStatus, List<String> diagnostics) {
        return new ConnectionTestResponse(false, method, message, errorCode, httpStatus, 0, diagnostics);
    }
}


package com.pms.onboarding.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PullTestResponse(
        String connectionStatus,
        long responseTimeMs,
        int httpStatus,
        int sampleRecordCount,
        String errorMessage
) {}

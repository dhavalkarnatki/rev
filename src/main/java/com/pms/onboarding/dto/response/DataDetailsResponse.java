package com.pms.onboarding.dto.response;

import java.util.List;

public record DataDetailsResponse(
        List<String> dataTypes,
        String frequency,
        Boolean historicalRequired,
        Integer historicalSyncDuration
) {}

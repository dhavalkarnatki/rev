package com.pms.selfservice.domain.dto;

import com.pms.selfservice.domain.enums.PmsType;

import java.util.List;

/**
 * Summary entry in the PMS types catalog list.
 */
public record PmsTypeSummary(
        PmsType type,
        String displayName,
        String description,
        List<String> supportedConnectivityMethods
) {}


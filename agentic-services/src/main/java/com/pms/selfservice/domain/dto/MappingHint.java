package com.pms.selfservice.domain.dto;

/**
 * Field mapping hint from source PMS field to internal canonical field.
 */
public record MappingHint(
        String sourceField,
        String targetField,
        double confidence,
        String notes
) {}


package com.pms.onboarding.dto.response;

public record FieldMappingResponse(
        String inputField,
        String outputField,
        int confidence,
        String source
) {}

package com.pms.onboarding.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record UpdateMappingRequest(
        @NotEmpty List<@Valid MappingChange> mappingChanges
) {
    public record MappingChange(
            @NotBlank String inputField,
            @NotBlank String outputField
    ) {}
}

package com.pms.selfservice.domain.model;

import com.pms.selfservice.domain.enums.PmsType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Incoming REST request body for creating a new onboarding submission.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OnboardingSubmissionRequest {

    @NotBlank(message = "Property name is required")
    @Size(max = 200)
    private String propertyName;

    @NotBlank(message = "Property code is required")
    @Size(max = 20, message = "Property code must be 20 characters or less")
    private String propertyCode;

    @NotBlank(message = "Contact email is required")
    @Email(message = "Contact email must be a valid email address")
    private String contactEmail;

    private String contactPhone;

    @NotNull(message = "PMS type is required")
    private PmsType pmsType;

    private String pmsVersion;

    @NotNull(message = "Connectivity configuration is required")
    @Valid
    private ConnectivityConfig connectivityConfig;

    @Size(max = 2000)
    private String notes;
}


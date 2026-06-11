package com.pms.onboarding.dto.response;

import java.time.LocalDate;

public record OnboardingDetailResponse(
        String onboardingId,
        String customerName,
        String vendorName,
        String status,
        LocalDate goLiveDate,
        String createdBy
) {}

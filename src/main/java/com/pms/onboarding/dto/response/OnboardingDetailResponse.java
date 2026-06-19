package com.pms.onboarding.dto.response;

import java.time.LocalDate;

public record OnboardingDetailResponse(
        String customerName,
        String vendorName,
        String assignedUserId,
        LocalDate goLiveDate,
        String status
) {}

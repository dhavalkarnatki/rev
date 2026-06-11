package com.pms.onboarding.service;

import com.pms.onboarding.dto.request.CreateOnboardingRequest;
import com.pms.onboarding.dto.request.UpdateBasicInfoRequest;
import com.pms.onboarding.dto.response.CreateOnboardingResponse;
import com.pms.onboarding.dto.response.OnboardingDetailResponse;

public interface OnboardingService {

    CreateOnboardingResponse createOnboarding(CreateOnboardingRequest request);

    OnboardingDetailResponse getOnboarding(String onboardingId);

    void updateBasicInfo(String onboardingId, UpdateBasicInfoRequest request);
}

package com.pms.onboarding.service;

import com.pms.onboarding.dto.request.CreateOnboardingRequest;
import com.pms.onboarding.dto.request.SaveDataDetailsRequest;
import com.pms.onboarding.dto.request.UpdateBasicInfoRequest;
import com.pms.onboarding.dto.response.CreateOnboardingResponse;
import com.pms.onboarding.dto.response.DataDetailsResponse;
import com.pms.onboarding.dto.response.OnboardingDetailResponse;
import com.pms.onboarding.dto.response.OnboardingSummaryResponse;
import com.pms.onboarding.dto.response.SaveDataDetailsResponse;

import java.util.List;

public interface OnboardingService {

    CreateOnboardingResponse createOnboarding(CreateOnboardingRequest request);

    OnboardingDetailResponse getOnboarding(String onboardingId);

    void updateBasicInfo(String onboardingId, UpdateBasicInfoRequest request);

    SaveDataDetailsResponse saveDataDetails(String onboardingId, SaveDataDetailsRequest request);

    DataDetailsResponse getDataDetails(String onboardingId);

    List<OnboardingSummaryResponse> getAllOnboardings();
}

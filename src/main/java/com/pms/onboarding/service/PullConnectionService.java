package com.pms.onboarding.service;

import com.pms.onboarding.dto.request.AddPullConnectionRequest;
import com.pms.onboarding.dto.request.PullTestRequest;
import com.pms.onboarding.dto.response.AddPullConnectionResponse;
import com.pms.onboarding.dto.response.PullTestResponse;

public interface PullConnectionService {

    AddPullConnectionResponse addPullConnection(AddPullConnectionRequest request);

    AddPullConnectionResponse updatePullConnection(AddPullConnectionRequest request);

    PullTestResponse testPullConnection(PullTestRequest request);

    PullTestResponse testPullConnectionByOnboarding(String onboardingId);
}

package com.pms.onboarding.service;

import com.pms.onboarding.dto.request.AddFtpConnectionRequest;
import com.pms.onboarding.dto.request.FtpTestRequest;
import com.pms.onboarding.dto.response.AddFtpConnectionResponse;
import com.pms.onboarding.dto.response.FtpTestResponse;

public interface FtpConnectionService {

    AddFtpConnectionResponse addFtpConnection(AddFtpConnectionRequest request);

    AddFtpConnectionResponse updateFtpConnection(AddFtpConnectionRequest request);

    FtpTestResponse testFtp(FtpTestRequest request);

    FtpTestResponse testFtpByOnboarding(String onboardingId);
}

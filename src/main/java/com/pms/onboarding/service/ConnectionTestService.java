package com.pms.onboarding.service;

import com.pms.onboarding.dto.request.AddPullConnectionRequest;
import com.pms.onboarding.dto.request.FtpTestRequest;
import com.pms.onboarding.dto.request.PullTestRequest;
import com.pms.onboarding.dto.request.WebhookTestRequest;
import com.pms.onboarding.dto.request.AddPushConnectionRequest;
import com.pms.onboarding.dto.response.AddPullConnectionResponse;
import com.pms.onboarding.dto.response.FtpTestResponse;
import com.pms.onboarding.dto.response.AddFtpConnectionResponse;
import com.pms.onboarding.dto.response.AddPushConnectionResponse;
import com.pms.onboarding.dto.response.PullTestResponse;
import com.pms.onboarding.dto.response.WebhookTestResponse;

public interface ConnectionTestService {

    AddPullConnectionResponse addPullConnection(AddPullConnectionRequest request);

    AddFtpConnectionResponse addFtpConnection(com.pms.onboarding.dto.request.AddFtpConnectionRequest request);

    AddFtpConnectionResponse updateFtpConnection(com.pms.onboarding.dto.request.AddFtpConnectionRequest request);

    AddPullConnectionResponse updatePullConnection(AddPullConnectionRequest request);

    AddPushConnectionResponse addPushConnection(AddPushConnectionRequest request);

    AddPushConnectionResponse updatePushConnection(AddPushConnectionRequest request);

    PullTestResponse testPullConnection(PullTestRequest request);

    PullTestResponse testPullConnectionByOnboarding(String onboardingId);

    WebhookTestResponse testWebhook(WebhookTestRequest request);

    FtpTestResponse testFtp(FtpTestRequest request);

    FtpTestResponse testFtpByOnboarding(String onboardingId);
}

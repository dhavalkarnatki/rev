package com.pms.onboarding.service;

import com.pms.onboarding.dto.request.AddPushConnectionRequest;
import com.pms.onboarding.dto.request.WebhookTestRequest;
import com.pms.onboarding.dto.response.AddPushConnectionResponse;
import com.pms.onboarding.dto.response.WebhookTestResponse;

public interface PushConnectionService {

    AddPushConnectionResponse addPushConnection(AddPushConnectionRequest request);

    AddPushConnectionResponse updatePushConnection(AddPushConnectionRequest request);

    WebhookTestResponse testWebhook(WebhookTestRequest request);
}

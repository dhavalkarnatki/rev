package com.pms.onboarding.service;

import com.pms.onboarding.dto.request.UpdateMappingRequest;
import com.pms.onboarding.dto.response.FieldMappingResponse;

import java.util.List;

public interface FieldMappingService {

    List<FieldMappingResponse> getMappings(String onboardingId);

    void updateMappings(String onboardingId, UpdateMappingRequest request);
}

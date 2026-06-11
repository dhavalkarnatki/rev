package com.pms.onboarding.service;

import com.pms.onboarding.model.OnboardingEntity;

import java.util.UUID;

public interface OnboardingLookupService {

    OnboardingEntity requireByIdentifier(String identifier);

    UUID requireUuid(String identifier);
}

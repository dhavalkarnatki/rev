package com.pms.onboarding.service.impl;

import com.pms.onboarding.exception.ResourceNotFoundException;
import com.pms.onboarding.model.OnboardingEntity;
import com.pms.onboarding.repository.OnboardingJpaRepository;
import com.pms.onboarding.service.OnboardingLookupService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OnboardingLookupServiceImpl implements OnboardingLookupService {

    private static final Logger log = LoggerFactory.getLogger(OnboardingLookupServiceImpl.class);

    private final OnboardingJpaRepository onboardingRepository;

    @Override
    public OnboardingEntity requireByIdentifier(String identifier) {
        log.debug("Looking up onboarding by identifier={}", identifier);
        return onboardingRepository.findByOnboardingCode(identifier)
                .or(() -> parseUuid(identifier).flatMap(onboardingRepository::findById))
                .orElseThrow(() -> {
                    log.warn("Onboarding not found: identifier={}", identifier);
                    return new ResourceNotFoundException("Onboarding", identifier);
                });
    }

    @Override
    public UUID requireUuid(String identifier) {
        UUID uuid = requireByIdentifier(identifier).getId();
        log.debug("Resolved identifier={} to uuid={}", identifier, uuid);
        return uuid;
    }

    private static Optional<UUID> parseUuid(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}

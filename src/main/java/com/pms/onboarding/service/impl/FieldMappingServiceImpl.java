package com.pms.onboarding.service.impl;

import com.pms.onboarding.dto.request.UpdateMappingRequest;
import com.pms.onboarding.dto.response.FieldMappingResponse;
import com.pms.onboarding.model.FieldMappingEntity;
import com.pms.onboarding.repository.FieldMappingJpaRepository;
import com.pms.onboarding.service.FieldMappingService;
import com.pms.onboarding.service.OnboardingLookupService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FieldMappingServiceImpl implements FieldMappingService {

    private static final Logger log = LoggerFactory.getLogger(FieldMappingServiceImpl.class);

    private final OnboardingLookupService onboardingLookup;
    private final FieldMappingJpaRepository fieldMappingRepository;

    @Override
    @Transactional(readOnly = true)
    public List<FieldMappingResponse> getMappings(String onboardingId) {
        UUID id = onboardingLookup.requireUuid(onboardingId);
        log.info("Fetching field mappings for onboardingId={}", id);
        return fieldMappingRepository.findByOnboardingId(id).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public void updateMappings(String onboardingId, UpdateMappingRequest request) {
        UUID id = onboardingLookup.requireUuid(onboardingId);
        Instant now = Instant.now();
        log.info("Updating {} field mappings for onboardingId={}", request.mappingChanges().size(), id);

        for (UpdateMappingRequest.MappingChange change : request.mappingChanges()) {
            fieldMappingRepository.findByOnboardingIdAndInputField(id, change.inputField())
                    .ifPresentOrElse(
                            existing -> {
                                existing.setOutputField(change.outputField());
                                existing.setUpdatedAt(now);
                                fieldMappingRepository.save(existing);
                                log.debug("Updated mapping: {} -> {}", change.inputField(), change.outputField());
                            },
                            () -> {
                                FieldMappingEntity entity = new FieldMappingEntity();
                                entity.setId(UUID.randomUUID());
                                entity.setOnboardingId(id);
                                entity.setInputField(change.inputField());
                                entity.setOutputField(change.outputField());
                                entity.setConfidence(BigDecimal.ZERO);
                                entity.setSource("MANUAL");
                                entity.setCreatedAt(now);
                                entity.setUpdatedAt(now);
                                fieldMappingRepository.save(entity);
                                log.debug("Created mapping: {} -> {}", change.inputField(), change.outputField());
                            }
                    );
        }
        log.info("Field mappings updated successfully for onboardingId={}", id);
    }

    private FieldMappingResponse toResponse(FieldMappingEntity entity) {
        return new FieldMappingResponse(
                entity.getInputField(),
                entity.getOutputField(),
                entity.getConfidence() != null ? entity.getConfidence().intValue() : 0,
                entity.getSource()
        );
    }
}

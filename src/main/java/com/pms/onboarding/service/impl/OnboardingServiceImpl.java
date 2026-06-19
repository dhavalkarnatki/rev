package com.pms.onboarding.service.impl;

import com.pms.onboarding.domain.enums.OnboardingStatus;
import com.pms.onboarding.dto.request.CreateOnboardingRequest;
import com.pms.onboarding.dto.request.SaveDataDetailsRequest;
import com.pms.onboarding.dto.request.UpdateBasicInfoRequest;
import com.pms.onboarding.dto.response.CreateOnboardingResponse;
import com.pms.onboarding.dto.response.DataDetailsResponse;
import com.pms.onboarding.dto.response.OnboardingDetailResponse;
import com.pms.onboarding.dto.response.SaveDataDetailsResponse;
import com.pms.onboarding.model.OnboardingEntity;
import com.pms.onboarding.repository.OnboardingJpaRepository;
import com.pms.onboarding.service.OnboardingIdGenerator;
import com.pms.onboarding.service.OnboardingLookupService;
import com.pms.onboarding.service.OnboardingService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OnboardingServiceImpl implements OnboardingService {

    private static final Logger log = LoggerFactory.getLogger(OnboardingServiceImpl.class);

    private final OnboardingJpaRepository onboardingRepository;
    private final OnboardingIdGenerator idGenerator;
    private final OnboardingLookupService onboardingLookup;

    @Override
    @Transactional
    public CreateOnboardingResponse createOnboarding(CreateOnboardingRequest request) {
        Instant now = Instant.now();
        String onboardingCode = idGenerator.generate(onboardingRepository.count() + 1);

        log.info("Creating onboarding: customer={}, vendor={}, code={}",
                request.customerName(), request.vendorName(), onboardingCode);

        OnboardingEntity onboarding = OnboardingEntity.builder()
                .customerName(request.customerName())
                .vendorName(request.vendorName())
                .onboardingCode(onboardingCode)
                .assignedUserId(request.assignedUserId() != null ? UUID.fromString(request.assignedUserId()) : null)
                .goLiveDate(request.goLiveDate())
                .status(OnboardingStatus.DRAFT)
                .currentStep("SECTION_A")
                .createdBy(request.assignedUserId() != null ? UUID.fromString(request.assignedUserId()) : null)
                .createdAt(now)
                .updatedAt(now)
                .build();

        OnboardingEntity saved = onboardingRepository.save(onboarding);
        log.info("Onboarding created: code={}, id={}", saved.getOnboardingCode(), saved.getId());

        return new CreateOnboardingResponse(
                saved.getOnboardingCode(),
                saved.getStatus().name(),
                saved.getCurrentStep()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public OnboardingDetailResponse getOnboarding(String onboardingId) {
        log.debug("Fetching onboarding details: id={}", onboardingId);
        OnboardingEntity onboarding = onboardingLookup.requireByIdentifier(onboardingId);
        return new OnboardingDetailResponse(
                onboarding.getCustomerName(),
                onboarding.getVendorName(),
                onboarding.getAssignedUserId() != null ? onboarding.getAssignedUserId().toString() : null,
                onboarding.getGoLiveDate(),
                onboarding.getStatus().name()
        );
    }

    @Override
    @Transactional
    public void updateBasicInfo(String onboardingId, UpdateBasicInfoRequest request) {
        log.info("Updating basic info for onboardingId={}", onboardingId);
        OnboardingEntity existing = onboardingLookup.requireByIdentifier(onboardingId);
        existing.setCustomerName(request.customerName());
        existing.setVendorName(request.vendorName());
        existing.setAssignedUserId(request.assignedUserId() != null ? UUID.fromString(request.assignedUserId()) : null);
        existing.setGoLiveDate(request.goLiveDate());
        existing.setUpdatedAt(Instant.now());
        onboardingRepository.save(existing);
        log.info("Basic info updated for onboardingId={}", onboardingId);
    }

    @Override
    @Transactional
    public SaveDataDetailsResponse saveDataDetails(String onboardingId, SaveDataDetailsRequest request) {
        log.info("Saving data details for onboardingId={}", onboardingId);
        OnboardingEntity existing = onboardingLookup.requireByIdentifier(onboardingId);
        existing.setDataTypes(request.dataTypes());
        existing.setFrequency(request.frequency());
        existing.setHistoricalRequired(request.historicalRequired());
        existing.setHistoricalSyncDuration(request.historicalSyncDuration());
        existing.setCurrentStep("SECTION_C");
        existing.setUpdatedAt(Instant.now());
        onboardingRepository.save(existing);
        log.info("Data details saved for onboardingId={}", onboardingId);
        return new SaveDataDetailsResponse("SAVED");
    }

    @Override
    @Transactional(readOnly = true)
    public DataDetailsResponse getDataDetails(String onboardingId) {
        OnboardingEntity onboarding = onboardingLookup.requireByIdentifier(onboardingId);
        return new DataDetailsResponse(
                onboarding.getDataTypes(),
                onboarding.getFrequency(),
                onboarding.getHistoricalRequired(),
                onboarding.getHistoricalSyncDuration()
        );
    }

}

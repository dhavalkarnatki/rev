package com.pms.onboarding.controller;

import com.pms.onboarding.dto.ApiResponse;
import com.pms.onboarding.dto.request.CreateOnboardingRequest;
import com.pms.onboarding.dto.request.SaveDataDetailsRequest;
import com.pms.onboarding.dto.request.UpdateBasicInfoRequest;
import com.pms.onboarding.dto.response.CreateOnboardingResponse;
import com.pms.onboarding.dto.response.DataDetailsResponse;
import com.pms.onboarding.dto.response.OnboardingDetailResponse;
import com.pms.onboarding.dto.response.OnboardingSummaryResponse;
import com.pms.onboarding.dto.response.SaveDataDetailsResponse;
import com.pms.onboarding.service.OnboardingService;

import java.util.List;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/onboardings")
@RequiredArgsConstructor
public class OnboardingController {

    private static final Logger log = LoggerFactory.getLogger(OnboardingController.class);

    private final OnboardingService onboardingService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreateOnboardingResponse> createOnboarding(
            @Valid @RequestBody CreateOnboardingRequest request) {
        log.info("createOnboarding: customer={}, vendor={}", request.customerName(), request.vendorName());
        return ApiResponse.success(onboardingService.createOnboarding(request));
    }

    @GetMapping
    public ApiResponse<List<OnboardingSummaryResponse>> getAllOnboardings() {
        log.info("getAllOnboardings");
        return ApiResponse.success(onboardingService.getAllOnboardings());
    }

    @GetMapping("/{id}")
    public ApiResponse<OnboardingDetailResponse> getOnboarding(@PathVariable String id) {
        log.info("getOnboarding: id={}", id);
        return ApiResponse.success(onboardingService.getOnboarding(id));
    }

    @PutMapping("/{id}/basic-info")
    public ApiResponse<Void> updateBasicInfo(
            @PathVariable String id,
            @Valid @RequestBody UpdateBasicInfoRequest request) {
        log.info("updateBasicInfo: id={}", id);
        onboardingService.updateBasicInfo(id, request);
        return ApiResponse.message("Basic information updated successfully");
    }

    @PutMapping("/{id}/data-details")
    public ApiResponse<SaveDataDetailsResponse> saveDataDetails(
            @PathVariable String id,
            @Valid @RequestBody SaveDataDetailsRequest request) {
        log.info("saveDataDetails: id={}", id);
        return ApiResponse.success(onboardingService.saveDataDetails(id, request));
    }

    @GetMapping("/{id}/data-details")
    public ApiResponse<DataDetailsResponse> getDataDetails(@PathVariable String id) {
        log.info("getDataDetails: id={}", id);
        return ApiResponse.success(onboardingService.getDataDetails(id));
    }

}

package com.pms.onboarding.controller;

import com.pms.onboarding.dto.ApiResponse;
import com.pms.onboarding.dto.request.AddPullConnectionRequest;
import com.pms.onboarding.dto.request.FtpTestRequest;
import com.pms.onboarding.dto.request.AddFtpConnectionRequest;
import com.pms.onboarding.dto.request.PullTestRequest;
import com.pms.onboarding.dto.request.WebhookTestRequest;
import com.pms.onboarding.dto.response.AddPullConnectionResponse;
import com.pms.onboarding.dto.response.FtpTestResponse;
import com.pms.onboarding.dto.response.AddFtpConnectionResponse;
import com.pms.onboarding.dto.response.PullTestResponse;
import com.pms.onboarding.dto.response.WebhookTestResponse;
import com.pms.onboarding.service.ConnectionTestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/onboardings")
@RequiredArgsConstructor
public class ConnectionTestController {

    private static final Logger log = LoggerFactory.getLogger(ConnectionTestController.class);

    private final ConnectionTestService connectionTestService;

    @PostMapping("/pull/add")
    public ApiResponse<AddPullConnectionResponse> addPullConnection(@Valid @RequestBody AddPullConnectionRequest request) {
        log.info("addPullConnection: onboardingId={}, endpointUrl={}", request.onboardingId(), request.endpointUrl());
        return ApiResponse.success(connectionTestService.addPullConnection(request));
    }

    @PutMapping("/pull/update")
    public ApiResponse<AddPullConnectionResponse> updatePullConnection(@Valid @RequestBody AddPullConnectionRequest request) {
        log.info("updatePullConnection: onboardingId={}, endpointUrl={}", request.onboardingId(), request.endpointUrl());
        return ApiResponse.success(connectionTestService.updatePullConnection(request));
    }

    @PostMapping("/{id}/pull/test")
    public ApiResponse<PullTestResponse> testPullConnection(@PathVariable String id) {
        log.info("testPullConnection: id={}", id);
        return ApiResponse.success(connectionTestService.testPullConnectionByOnboarding(id));
    }

    @PostMapping("/{id}/ftp/test")
    public ApiResponse<FtpTestResponse> testFtpByOnboarding(@PathVariable String id) {
        log.info("testFtpByOnboarding: id={}", id);
        return ApiResponse.success(connectionTestService.testFtpByOnboarding(id));
    }

    @PostMapping("/webhook/test")
    public ApiResponse<WebhookTestResponse> testWebhook(@Valid @RequestBody WebhookTestRequest request) {
        log.info("testWebhook: onboardingId={}", request.onboardingId());
        return ApiResponse.success(connectionTestService.testWebhook(request));
    }

    @PostMapping("/ftp/test")
    public ApiResponse<FtpTestResponse> testFtp(@Valid @RequestBody FtpTestRequest request) {
        log.info("testFtp: host={}", request.host());
        return ApiResponse.success(connectionTestService.testFtp(request));
    }

    @PostMapping("/ftp/add")
    public ApiResponse<AddFtpConnectionResponse> addFtpConnection(@Valid @RequestBody AddFtpConnectionRequest request) {
        log.info("addFtpConnection: onboardingId={}, host={}, protocol={}", request.onboardingId(), request.host(), request.protocol());
        return ApiResponse.success(connectionTestService.addFtpConnection(request));
    }

    @PutMapping("/ftp/update")
    public ApiResponse<AddFtpConnectionResponse> updateFtpConnection(@Valid @RequestBody AddFtpConnectionRequest request) {
        log.info("updateFtpConnection: onboardingId={}, host={}, protocol={}", request.onboardingId(), request.host(), request.protocol());
        return ApiResponse.success(connectionTestService.updateFtpConnection(request));
    }
}

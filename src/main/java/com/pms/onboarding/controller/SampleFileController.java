package com.pms.onboarding.controller;

import com.pms.onboarding.dto.ApiResponse;
import com.pms.onboarding.dto.response.SampleFileUploadResponse;
import com.pms.onboarding.service.SampleFileService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/onboardings/{id}/sample-file")
@RequiredArgsConstructor
public class SampleFileController {

    private static final Logger log = LoggerFactory.getLogger(SampleFileController.class);

    private final SampleFileService sampleFileService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<SampleFileUploadResponse> uploadSampleFile(
            @PathVariable String id,
            @RequestParam("file") MultipartFile file,
            @RequestParam("fileType") String fileType,
            @RequestParam("type") String type) {
        log.info("uploadSampleFile: onboardingId={}, fileName={}, fileType={}, type={}", id, file.getOriginalFilename(), fileType, type);
        return ApiResponse.success(sampleFileService.uploadSampleFile(id, file, fileType, type));
    }
}

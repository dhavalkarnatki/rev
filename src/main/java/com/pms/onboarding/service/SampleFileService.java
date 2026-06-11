package com.pms.onboarding.service;

import com.pms.onboarding.dto.response.SampleFileUploadResponse;
import org.springframework.web.multipart.MultipartFile;

public interface SampleFileService {

    SampleFileUploadResponse uploadSampleFile(String onboardingId, MultipartFile file, String fileType, String type);
}

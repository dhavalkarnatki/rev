package com.pms.onboarding.dto.response;

public record SampleFileUploadResponse(
        String fileId,
        String fileName,
        int recordsDetected,
        long fileSize
) {}

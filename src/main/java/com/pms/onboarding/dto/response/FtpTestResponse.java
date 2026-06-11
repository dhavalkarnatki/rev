package com.pms.onboarding.dto.response;

public record FtpTestResponse(
        String connectionStatus,
        boolean folderExists,
        boolean readPermission,
        boolean writePermission,
        int sampleFilesFound
) {}

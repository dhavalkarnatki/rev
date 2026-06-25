package com.pms.selfservice.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@Data
@ConfigurationProperties(prefix = "onboarding.file-upload")
public class FileUploadProperties {
    private int maxSizeMb = 5;
    private List<String> allowedContentTypes = List.of("application/json", "text/csv", "text/plain");
    private List<String> allowedExtensions = List.of("json", "csv", "txt");
}


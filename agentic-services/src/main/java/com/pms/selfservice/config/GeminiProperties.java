package com.pms.selfservice.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "google.ai")
public class GeminiProperties {
    private String apiKey = "";
    private String model = "gemini-2.5-flash";
    private String baseUrl = "https://generativelanguage.googleapis.com";
    /**
     * Gemini REST API version segment used in the URL path.
     * <p>
     * Supported values are typically {@code v1} (current stable) or {@code v1beta} (legacy).
     */
    private String apiVersion = "v1";
    private int timeoutSeconds = 120;
    private int maxRetries = 2;
    /** Max tokens requested from Gemini for the main analysis JSON response. */
    private int maxOutputTokens = 8192;

    /** Max tokens requested from Gemini for the XSLT-only generation call. */
    private int xsltMaxOutputTokens = 32768;
}


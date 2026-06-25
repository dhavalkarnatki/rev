package com.pms.selfservice.integration.ai.model;

import java.util.List;

/**
 * Gemini REST API request structure.
 * Serialised directly to the generateContent body.
 */
public record GeminiRequest(
        List<Content> contents,
        GenerationConfig generationConfig
) {
    public record Content(String role, List<Part> parts) {}
    public record Part(String text) {}
    public record GenerationConfig(
            double temperature,
            int maxOutputTokens
    ) {}
}


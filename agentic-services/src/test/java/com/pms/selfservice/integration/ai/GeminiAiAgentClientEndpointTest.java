package com.pms.selfservice.integration.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeminiAiAgentClientEndpointTest {

    @Test
    void resolveBaseUrl_stripsTrailingSlashAndVersionSuffix() {
        assertEquals("https://generativelanguage.googleapis.com",
            GeminiAiAgentClient.resolveBaseUrl("https://generativelanguage.googleapis.com/"));

        assertEquals("https://generativelanguage.googleapis.com",
            GeminiAiAgentClient.resolveBaseUrl("https://generativelanguage.googleapis.com/v1beta"));

        assertEquals("https://generativelanguage.googleapis.com",
            GeminiAiAgentClient.resolveBaseUrl("https://generativelanguage.googleapis.com/v1"));

        assertEquals("https://generativelanguage.googleapis.com",
            GeminiAiAgentClient.resolveBaseUrl("https://generativelanguage.googleapis.com/v1/"));
    }

    @Test
    void resolvePathTemplate_defaultsToV1AndNormalizesSlashes() {
        assertEquals("/v1/models/{model}:generateContent",
            GeminiAiAgentClient.resolvePathTemplate(null));

        assertEquals("/v1/models/{model}:generateContent",
            GeminiAiAgentClient.resolvePathTemplate(""));

        assertEquals("/v1beta/models/{model}:generateContent",
            GeminiAiAgentClient.resolvePathTemplate("v1beta"));

        assertEquals("/v1/models/{model}:generateContent",
            GeminiAiAgentClient.resolvePathTemplate("/v1/"));
    }

    @Test
    void resolveModel_stripsLatestSuffixOnV1() {
        assertEquals("gemini-1.5-pro",
            GeminiAiAgentClient.resolveModel("gemini-1.5-pro-latest", "v1"));

        assertEquals("gemini-1.5-pro-latest",
            GeminiAiAgentClient.resolveModel("gemini-1.5-pro-latest", "v1beta"));
    }

    @Test
    void resolveModel_stripsModelsPrefix() {
        assertEquals("gemini-2.5-flash",
            GeminiAiAgentClient.resolveModel("models/gemini-2.5-flash", "v1"));
    }

    @Test
    void resolveModel_aliasesLegacyModelsOnV1() {
        assertEquals("gemini-2.5-flash",
            GeminiAiAgentClient.resolveModel("gemini-1.5-pro", "v1"));
    }

    @Test
    void extractFirstJsonObject_stripsMarkdownFences() {
        String raw = "```json\n{\"ok\":true}\n```";
        assertEquals("{\"ok\":true}", GeminiAiAgentClient.extractFirstJsonObject(raw));
    }
}


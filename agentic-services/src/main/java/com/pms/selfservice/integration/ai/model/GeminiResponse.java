package com.pms.selfservice.integration.ai.model;

import java.util.List;

/**
 * Gemini REST API response structure.
 */
public record GeminiResponse(
        List<Candidate> candidates,
        PromptFeedback promptFeedback
) {
    public record Candidate(Content content, String finishReason) {}
    public record Content(List<Part> parts, String role) {}
    public record Part(String text) {}
    public record PromptFeedback(String blockReason) {}

    /** Extracts the first text part from the response. */
    public String extractText() {
        if (candidates == null || candidates.isEmpty()) return "";
        var content = candidates.get(0).content();
        if (content == null || content.parts() == null || content.parts().isEmpty()) return "";
        return content.parts().get(0).text();
    }
}


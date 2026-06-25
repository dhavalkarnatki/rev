package com.pms.selfservice.domain.dto;

import java.util.List;

/**
 * Structured AI analysis response returned by the Gemini-powered agent.
 * All fields match the JSON schema that Gemini is instructed to produce.
 */
public record AiAnalysisResponse(
        String submissionId,
        String summary,
        List<String> identifiedFields,
        List<MappingHint> mappingHints,
        List<String> validationWarnings,
        JiraDraft jiraDraft,
        List<String> transformationHints,
        String xslt, // Added field for XSLT
        List<String> recommendedNextSteps,
        long processingTimeMs,
        boolean aiEnhanced  // false when stub AI client is used
) {}

package com.pms.selfservice.integration.ai;

import com.pms.selfservice.domain.dto.AiAnalysisResponse;
import com.pms.selfservice.domain.model.AgentContext;

/**
 * Port for AI-powered onboarding analysis.
 * Primary implementation uses Gemini; stub is used when no API key is configured.
 */
public interface AiAgentClient {
    AiAnalysisResponse analyze(AgentContext context);
    String generateXslt(String prompt);
}


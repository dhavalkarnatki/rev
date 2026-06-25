package com.pms.selfservice.integration.ai.tools;

import com.pms.selfservice.domain.model.AgentContext;

/**
 * Marker contract for agent tools that run before the Gemini call.
 * Each tool produces a structured result that is injected into the prompt context.
 */
public interface AgentTool {
    String getName();
    Object execute(AgentContext context);
}


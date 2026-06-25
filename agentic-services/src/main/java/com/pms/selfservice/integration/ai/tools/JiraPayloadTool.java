package com.pms.selfservice.integration.ai.tools;

import com.pms.selfservice.domain.model.AgentContext;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates a draft Jira ticket summary and description from the onboarding context.
 * Template-based; Gemini further refines these in the final AI call.
 */
@Component
public class JiraPayloadTool implements AgentTool {

    @Override
    public String getName() {
        return "JiraPayloadTool";
    }

    @Override
    public Object execute(AgentContext context) {
        String summary = buildSummary(context);
        String description = buildDescription(context);
        return Map.of(
            "summary", summary,
            "description", description,
            "priority", "Medium",
            "labels", List.of("onboarding", "pms-integration",
                context.getPmsType() != null ? context.getPmsType().name().toLowerCase() : "custom")
        );
    }

    private String buildSummary(AgentContext ctx) {
        return String.format("[Onboarding] %s — %s (%s, %s)",
            ctx.getPropertyName() != null ? ctx.getPropertyName() : "Unknown Property",
            ctx.getPmsType() != null ? ctx.getPmsType().getDisplayName() : "Unknown PMS",
            ctx.getConnectivityMethod() != null ? ctx.getConnectivityMethod().name() : "TBD",
            ctx.getInputFormat() != null ? ctx.getInputFormat().name() : "TBD");
    }

    private String buildDescription(AgentContext ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("h2. PMS Onboarding Request\n\n");
        sb.append("*Property:* ").append(ctx.getPropertyName()).append("\n");
        sb.append("*Property Code:* ").append(ctx.getPropertyCode()).append("\n");
        sb.append("*PMS Type:* ").append(ctx.getPmsType() != null ? ctx.getPmsType().getDisplayName() : "N/A").append("\n");
        sb.append("*Connectivity:* ").append(ctx.getConnectivityMethod()).append("\n");
        sb.append("*Input Format:* ").append(ctx.getInputFormat()).append("\n");
        sb.append("*Data Types:* ").append(ctx.getDataTypes()).append("\n");
        sb.append("*Frequency:* ").append(ctx.getFrequency()).append("\n");
        sb.append("*Submission ID:* ").append(ctx.getSubmissionId()).append("\n\n");
        if (ctx.getSampleFileName() != null) {
            sb.append("*Sample File:* ").append(ctx.getSampleFileName())
              .append(" (").append(ctx.getSampleFileSizeBytes()).append(" bytes)\n\n");
        }
        if (ctx.getNotes() != null && !ctx.getNotes().isBlank()) {
            sb.append("h3. Notes\n").append(ctx.getNotes()).append("\n\n");
        }
        sb.append("h3. Next Steps\n");
        sb.append("# Review connectivity configuration\n");
        sb.append("# Validate sample data\n");
        sb.append("# Configure field mappings\n");
        sb.append("# Run integration test\n");
        sb.append("# Sign-off and go-live\n");
        return sb.toString();
    }
}


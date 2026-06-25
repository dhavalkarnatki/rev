package com.pms.selfservice.integration.ai;

import com.pms.selfservice.domain.dto.AiAnalysisResponse;
import com.pms.selfservice.domain.dto.JiraDraft;
import com.pms.selfservice.domain.dto.MappingHint;
import com.pms.selfservice.domain.model.AgentContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * No-op AI client used when no Gemini API key is configured.
 * Returns a template response so the API remains functional.
 * When an output template or reference XSLT is provided, generates a real
 * deterministic XSLT using {@link XsltFallbackGenerator} (with correct
 * namespace declarations) rather than a placeholder comment.
 */
@Slf4j
public class StubAiAgentClient implements AiAgentClient {

    @Override
    public AiAnalysisResponse analyze(AgentContext context) {
        log.info("StubAiAgentClient.analyze called submissionId={} — configure GOOGLE_AI_API_KEY for real AI",
            context.getSubmissionId());

        JiraDraft draft = new JiraDraft(
            "[Onboarding] " + context.getPropertyName() + " — " + context.getPmsType(),
            "PMS onboarding request submitted. AI analysis not available (no API key configured).",
            "Medium", "Task"
        );

        // Generate a real XSLT when the user supplied an output template or reference XSLT
        boolean hasTemplate = StringUtils.hasText(context.getOutputTemplateContent());
        boolean hasRefXslt  = StringUtils.hasText(context.getReferenceXsltContent());

        String xslt;
        String summaryNote;
        if (hasTemplate || hasRefXslt) {
            xslt = XsltFallbackGenerator.generate(context);
            // Post-process to ensure namespace declarations from reference XSLT are applied
            xslt = XsltPostProcessor.normalize(xslt, context.getReferenceXsltContent());
            summaryNote = "AI analysis not available (no API key). "
                + "A deterministic XSLT with correct namespace declarations (xmlns:xs, xmlns:fn) "
                + "was generated from your "
                + (hasTemplate ? "output template" : "reference XSLT")
                + ". Set GOOGLE_AI_API_KEY for AI-enhanced field mapping.";
            log.info("StubAiAgentClient generated deterministic XSLT submissionId={} hasTemplate={} hasRefXslt={}",
                context.getSubmissionId(), hasTemplate, hasRefXslt);
        } else {
            xslt = XsltFallbackGenerator.generate(context); // returns minimalSkeleton()
            summaryNote = "AI analysis not available — Gemini API key is not configured. "
                + "Set GOOGLE_AI_API_KEY environment variable to enable AI-powered analysis. "
                + "Upload an output template in Step 2 for a more complete XSLT skeleton.";
        }

        return new AiAnalysisResponse(
            context.getSubmissionId(),
            summaryNote,
            List.of(),
            List.of(new MappingHint("(configure AI)", "(to get hints)", 0.0,
                "Set GOOGLE_AI_API_KEY to enable mapping hints")),
            List.of("AI analysis disabled — manual field mapping review required"),
            draft,
            List.of("Review input format and map fields manually using the MappingHintTool baseline hints"),
            xslt,
            List.of(
                "1. Configure GOOGLE_AI_API_KEY environment variable",
                "2. Re-submit the AI analysis request",
                "3. Review field mappings with the onboarding team",
                "4. Validate sample data",
                "5. Schedule integration test"
            ),
            0L,
            false
        );
    }

    @Override
    public String generateXslt(String prompt) {
        log.info("StubAiAgentClient.generateXslt called — configure GOOGLE_AI_API_KEY for real AI");
        return "<!-- Stub XSLT - configure GOOGLE_AI_API_KEY for AI-generated XSLT -->";
    }
}



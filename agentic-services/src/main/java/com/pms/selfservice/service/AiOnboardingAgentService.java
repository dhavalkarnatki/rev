package com.pms.selfservice.service;

import com.pms.selfservice.domain.dto.AiAnalysisResponse;
import com.pms.selfservice.domain.model.AgentContext;
import com.pms.selfservice.domain.model.AgentContext.OutputTemplateType;
import com.pms.selfservice.domain.model.ConnectivityConfig;
import com.pms.selfservice.domain.model.OnboardingRecord;
import com.pms.selfservice.integration.ai.XsltFallbackGenerator;
import com.pms.selfservice.integration.ai.XsltPostProcessor;
import com.pms.selfservice.integration.ai.AiAgentClient;
import com.pms.selfservice.integration.ai.tools.*;
import com.pms.selfservice.service.repository.SubmissionRepository;
import com.pms.selfservice.util.XsltValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import static com.pms.selfservice.util.FileValidationUtils.readSampleContent;

/**
 * Orchestrates the agentic AI flow:
 * 1. Fetch submission from repository
 * 2. Execute pre-AI tools (SampleProfiler, ConnectivityReadiness, JiraPayload, MappingHint, Xslt)
 * 3. Build AgentContext with all tool results
 * 4. Call Gemini via AiAgentClient
 * 5. Return structured AiAnalysisResponse
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiOnboardingAgentService {

    // Keep enough content so JSON/XML is not truncated (which breaks parsing and AI analysis).
    // PromptBuilder itself only prints short previews, so this doesn't bloat prompts.
    private static final int SAMPLE_PREVIEW_CHARS = 200_000;

    private final SubmissionRepository       repository;
    private final AiAgentClient              aiAgentClient;
    private final SampleProfilerTool         sampleProfilerTool;
    private final ConnectivityReadinessTool  connectivityReadinessTool;
    private final JiraPayloadTool            jiraPayloadTool;
    private final MappingHintTool            mappingHintTool;
    private final XsltGenerationTool         xsltGenerationTool;

    /**
     * Runs the full agentic analysis for an existing submission.
     *
     * @param submissionId   the submission to analyse
     * @param sampleFile     optional additional sample file (raw JSON/CSV/TXT)
     * @param outputTemplate optional output template (e.g. canonical XML) used to guide XSLT generation
     * @param referenceXslt  optional reference XSLT (e.g. the downloaded sample-reference.xslt) used
     *                       as a style/pattern guide — the AI mirrors its namespace declarations and
     *                       transformation patterns in the generated XSLT
     */
    public AiAnalysisResponse analyze(String submissionId,
                                      MultipartFile sampleFile,
                                      MultipartFile outputTemplate,
                                      MultipartFile referenceXslt) {
        OnboardingRecord record = repository.findById(submissionId)
            .orElseThrow(() -> new NoSuchElementException("Submission not found: " + submissionId));

        log.info("AI agent analysis start submissionId={} pmsType={}", submissionId, record.getPmsType());

        // Read sample file content
        String sampleContent  = readSampleContent(sampleFile, SAMPLE_PREVIEW_CHARS);
        String sampleFileName = sampleFile != null && !sampleFile.isEmpty()
            ? sampleFile.getOriginalFilename() : record.getSampleFileName();
        long sampleSize = sampleFile != null ? sampleFile.getSize() : record.getSampleFileSizeBytes();

        // Read output template (optional)
        String outputTemplateContent = readSampleContent(outputTemplate, SAMPLE_PREVIEW_CHARS);
        String outputTemplateName = outputTemplate != null && !outputTemplate.isEmpty()
            ? outputTemplate.getOriginalFilename() : null;
        long outputTemplateSize = outputTemplate != null ? outputTemplate.getSize() : 0L;
        
        // Detect template type (XML or JSON) based on file extension
        OutputTemplateType outputTemplateType = OutputTemplateType.XML; // default
        if (outputTemplateName != null) {
            String ext = outputTemplateName.substring(outputTemplateName.lastIndexOf('.') + 1).toLowerCase();
            if (ext.equals("json")) {
                outputTemplateType = OutputTemplateType.JSON;
            }
        }

        // Read reference XSLT (optional style/pattern guide)
        String referenceXsltContent = readSampleContent(referenceXslt, SAMPLE_PREVIEW_CHARS);
        String referenceXsltName = referenceXslt != null && !referenceXslt.isEmpty()
            ? referenceXslt.getOriginalFilename() : null;

        ConnectivityConfig cfg = record.getConnectivityConfig();

        // Build partial context (pre-tool)
        AgentContext baseCtx = AgentContext.builder()
            .submissionId(submissionId)
            .propertyName(record.getPropertyName())
            .propertyCode(record.getPropertyCode())
            .pmsType(record.getPmsType())
            .connectivityMethod(cfg != null ? cfg.getMethod() : null)
            .inputFormat(cfg != null ? cfg.getInputFormat() : null)
            .dataTypes(cfg != null ? cfg.getDataTypes() : null)
            .frequency(cfg != null ? cfg.getFrequency() : null)
            .notes(record.getNotes())
            .sampleContent(sampleContent)
            .sampleFileName(sampleFileName)
            .sampleFileSizeBytes(sampleSize)
            // Store connectivity config in toolResults for ConnectivityReadinessTool
            .toolResults(Map.of("connectivityConfig", cfg != null ? cfg : new ConnectivityConfig()))
            .outputTemplateFileName(outputTemplateName)
            .outputTemplateFileSizeBytes(outputTemplateSize)
            .outputTemplateContent(outputTemplateContent)
            .outputTemplateType(outputTemplateType)
            .referenceXsltFileName(referenceXsltName)
            .referenceXsltContent(referenceXsltContent)
            .build();

        // ── Execute pre-AI tools ────────────────────────────────────────────
        Map<String, Object> toolResults = new LinkedHashMap<>();
        toolResults.put("connectivityConfig", cfg != null ? cfg : new ConnectivityConfig());

        executeToolSafely(sampleProfilerTool, baseCtx, toolResults);
        executeToolSafely(connectivityReadinessTool, baseCtx, toolResults);
        executeToolSafely(jiraPayloadTool, baseCtx, toolResults);
        executeToolSafely(mappingHintTool, baseCtx, toolResults);
        executeToolSafely(xsltGenerationTool, baseCtx, toolResults);

        // ── Rebuild context with full tool results ──────────────────────────
        AgentContext enrichedCtx = AgentContext.builder()
            .submissionId(baseCtx.getSubmissionId())
            .propertyName(baseCtx.getPropertyName())
            .propertyCode(baseCtx.getPropertyCode())
            .pmsType(baseCtx.getPmsType())
            .connectivityMethod(baseCtx.getConnectivityMethod())
            .inputFormat(baseCtx.getInputFormat())
            .dataTypes(baseCtx.getDataTypes())
            .frequency(baseCtx.getFrequency())
            .notes(baseCtx.getNotes())
            .sampleContent(sampleContent)
            .sampleFileName(sampleFileName)
            .sampleFileSizeBytes(sampleSize)
            .toolResults(Map.copyOf(toolResults))
            .outputTemplateFileName(outputTemplateName)
            .outputTemplateFileSizeBytes(outputTemplateSize)
            .outputTemplateContent(outputTemplateContent)
            .outputTemplateType(outputTemplateType)
            .referenceXsltFileName(referenceXsltName)
            .referenceXsltContent(referenceXsltContent)
            .build();

        // ── Call AI ─────────────────────────────────────────────────────────
        boolean hasOutputTemplate = outputTemplateContent != null && !outputTemplateContent.isBlank();
        boolean hasReferenceXslt  = referenceXsltContent  != null && !referenceXsltContent.isBlank();

        try {
            AiAnalysisResponse result = aiAgentClient.analyze(enrichedCtx);

            // Post-process: if the AI returned XSLT, enforce canonical namespace declarations.
            // This guarantees xmlns:xs, xmlns:fn, exclude-result-prefixes are always present
            // regardless of whether the AI honoured the reference XSLT style guide.
            if (result.xslt() != null && !result.xslt().isBlank()
                && !result.xslt().startsWith("<!--")) {
                boolean isJsonTemplate = outputTemplateType == OutputTemplateType.JSON;
                String processedXslt = XsltPostProcessor.normalize(
                    result.xslt(), referenceXsltContent, isJsonTemplate);
                
                // Validate the processed XSLT for accuracy and correctness
                String expectedOutputMethod = isJsonTemplate ? "text" : "xml";
                XsltValidator.ValidationResult validation = XsltValidator.validate(processedXslt, expectedOutputMethod);
                
                if (!validation.success()) {
                    log.warn("XSLT validation failed for submissionId={}, errors: {}", 
                        submissionId, String.join(", ", validation.errors()));
                    // If validation fails, use fallback generator instead
                    String fallbackXslt = XsltFallbackGenerator.generate(enrichedCtx);
                    result = new AiAnalysisResponse(
                        result.submissionId(), result.summary(), result.identifiedFields(),
                        result.mappingHints(), result.validationWarnings(), result.jiraDraft(),
                        result.transformationHints(), fallbackXslt,
                        result.recommendedNextSteps(), result.processingTimeMs(), result.aiEnhanced()
                    );
                } else if (!validation.warnings().isEmpty()) {
                    log.debug("XSLT validation warnings for submissionId={}: {}", 
                        submissionId, String.join(", ", validation.warnings()));
                }
                
                if (!processedXslt.equals(result.xslt())) {
                    log.debug("XsltPostProcessor applied namespace normalisation submissionId={}", submissionId);
                    result = new AiAnalysisResponse(
                        result.submissionId(), result.summary(), result.identifiedFields(),
                        result.mappingHints(), result.validationWarnings(), result.jiraDraft(),
                        result.transformationHints(), processedXslt,
                        result.recommendedNextSteps(), result.processingTimeMs(), result.aiEnhanced()
                    );
                }
            }

            // If the AI did not generate XSLT, fall back to the deterministic generator
            // whenever the user provided an output template OR a reference XSLT.
            if ((result.xslt() == null || result.xslt().isBlank() || result.xslt().startsWith("<!--"))
                && (hasOutputTemplate || hasReferenceXslt)) {

                log.info("AI returned no usable XSLT — generating deterministic fallback submissionId={}", submissionId);
                String fallbackXslt = XsltFallbackGenerator.generate(enrichedCtx);
                result = new AiAnalysisResponse(
                    result.submissionId(),
                    result.summary() + "\n\nNOTE: AI did not generate XSLT. "
                        + "A fallback XSLT was generated with correct namespace declarations "
                        + "(xmlns:xs, xmlns:fn) and raw sample field mappings where they could be inferred.",
                    result.identifiedFields(), result.mappingHints(),
                    result.validationWarnings(), result.jiraDraft(),
                    appendManualActionHint(result.transformationHints()), fallbackXslt,
                    result.recommendedNextSteps(), result.processingTimeMs(), result.aiEnhanced()
                );
            }

            log.info("AI agent analysis complete submissionId={} aiEnhanced={} latencyMs={}",
                submissionId, result.aiEnhanced(), result.processingTimeMs());
            return result;
        } catch (Exception e) {
            // Gemini can be temporarily unavailable (503 high demand) or time out.
            // Return a deterministic fallback so the user still gets a usable XSLT.
            log.warn("AI agent analysis failed submissionId={} error={}", submissionId, e.getMessage());

            List<String> hints = List.of();
            Object xsltTool = toolResults.get("XsltGenerationTool");
            if (xsltTool instanceof Map<?, ?> m) {
                Object th = m.get("transformationHints");
                if (th instanceof List<?> list) {
                    hints = list.stream().map(String::valueOf).toList();
                }
            }

            // Generate a fallback XSLT when the output template or reference XSLT was supplied
            String fallbackXslt = null;
            if (hasOutputTemplate || hasReferenceXslt) {
                fallbackXslt = XsltFallbackGenerator.generate(enrichedCtx);
                log.info("Generated deterministic fallback XSLT after AI failure submissionId={}", submissionId);
            }

            return new AiAnalysisResponse(
                submissionId,
                "AI analysis is temporarily unavailable (" + e.getClass().getSimpleName()
                    + ": " + e.getMessage() + "). "
                    + (fallbackXslt != null
                        ? "A fallback XSLT with correct namespace declarations was generated from your template."
                        : "Please retry in a few minutes."),
                List.of(), List.of(),
                List.of("AI unavailable — retry later"),
                null, hints, fallbackXslt,
                List.of("Retry AI analysis", "Validate sample payload", "Confirm target output template"),
                0L, false
            );
        }
    }

    private static List<String> appendManualActionHint(List<String> hints) {
        if (hints == null || hints.isEmpty()) {
            return List.of("Review generated XSLT mappings and complete any TODO markers for fields not present in the raw sample.");
        }
        var out = new java.util.ArrayList<>(hints);
        out.add("Review generated XSLT mappings and complete any TODO markers for fields not present in the raw sample.");
        return out;
    }

    private void executeToolSafely(AgentTool tool, AgentContext ctx, Map<String, Object> results) {
        try {
            Object r = tool.execute(ctx);
            results.put(tool.getName(), r);
            log.debug("Tool {} executed successfully", tool.getName());
        } catch (Exception e) {
            log.warn("Tool {} failed: {}", tool.getName(), e.getMessage());
            results.put(tool.getName(), Map.of("error", e.getMessage(), "status", "TOOL_ERROR"));
        }
    }
}


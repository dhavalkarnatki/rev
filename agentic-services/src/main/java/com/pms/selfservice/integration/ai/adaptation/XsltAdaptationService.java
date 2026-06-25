package com.pms.selfservice.integration.ai.adaptation;

import com.pms.selfservice.integration.ai.AiAgentClient;
import com.pms.selfservice.integration.ai.domain.DomainDetector;
import com.pms.selfservice.integration.ai.json.JsonSchemaAnalyzer;
import com.pms.selfservice.integration.ai.mapping.MappingEngine;
import com.pms.selfservice.integration.ai.mapping.FieldMapping;
import com.pms.selfservice.integration.ai.xslt.GenericXsltLoader;
import com.pms.selfservice.integration.ai.xslt.GenericXsltTemplate;
import com.pms.selfservice.integration.ai.xslt.JsonSchemaAnalysis;
import com.pms.selfservice.integration.ai.xslt.JsonStructureAnalyzer;
import com.pms.selfservice.integration.ai.xslt.PlaceholderFiller;
import com.pms.selfservice.integration.ai.xslt.FieldPathValidator;
import com.pms.selfservice.integration.ai.xslt.SimilarityMatcher;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;

/**
 * Service for orchestrating XSLT adaptation using generic templates.
 */
@Slf4j
public class XsltAdaptationService {

    private final DomainDetector domainDetector;
    private final GenericXsltLoader genericXsltLoader;
    private final JsonSchemaAnalyzer jsonSchemaAnalyzer;
    private final MappingEngine mappingEngine;
    private final XsltAdaptationPromptBuilder promptBuilder;
    private final PlaceholderFiller placeholderFiller;
    private final AiAgentClient aiClient;
    private final JsonStructureAnalyzer jsonStructureAnalyzer;
    private final FieldPathValidator fieldPathValidator;
    private final SimilarityMatcher similarityMatcher;

    public XsltAdaptationService(
        DomainDetector domainDetector,
        GenericXsltLoader genericXsltLoader,
        JsonSchemaAnalyzer jsonSchemaAnalyzer,
        MappingEngine mappingEngine,
        XsltAdaptationPromptBuilder promptBuilder,
        PlaceholderFiller placeholderFiller,
        AiAgentClient aiClient,
        JsonStructureAnalyzer jsonStructureAnalyzer,
        FieldPathValidator fieldPathValidator,
        SimilarityMatcher similarityMatcher
    ) {
        this.domainDetector = domainDetector;
        this.genericXsltLoader = genericXsltLoader;
        this.jsonSchemaAnalyzer = jsonSchemaAnalyzer;
        this.mappingEngine = mappingEngine;
        this.promptBuilder = promptBuilder;
        this.placeholderFiller = placeholderFiller;
        this.aiClient = aiClient;
        this.jsonStructureAnalyzer = jsonStructureAnalyzer;
        this.fieldPathValidator = fieldPathValidator;
        this.similarityMatcher = similarityMatcher;
    }

    /**
     * Backward-compatible entry point — auto-detects domain with no user override.
     */
    public XsltAdaptationResponse adaptXslt(String rawJson) {
        return adaptXslt(rawJson, null);
    }

    /**
     * Adapts a generic XSLT template to work with a specific raw JSON structure.
     * If domainOverride is non-null, it is validated against auto-detection.
     * On mismatch the auto-detected domain is used and a mismatchNote is set in the response.
     */
    public XsltAdaptationResponse adaptXslt(String rawJson, DomainDetector.BusinessDomain domainOverride) {
        try {
            log.info("Starting XSLT adaptation (domainOverride={})", domainOverride);

            // Step 1: Always auto-detect — needed for mismatch check and score reporting
            DomainDetector.DomainDetectionResult detection = domainDetector.detectDomain(rawJson);
            log.info("Auto-detected domain: {} via {}", detection.getDomain(), detection.getDetectionMethod());

            // Step 1.5: Validate override — switch to detected domain on mismatch
            DomainDetector.BusinessDomain domain;
            String mismatchNote = null;
            boolean domainMismatch = false;

            DomainDetector.BusinessDomain detectedDomain = detection.getDomain();
            if (domainOverride != null) {
                if (detectedDomain == DomainDetector.BusinessDomain.OTHER) {
                    // Detection is uncertain (score below threshold) — honour the explicit override
                    domain = domainOverride;
                    log.info("Detection returned OTHER (low confidence); honouring domainOverride={}", domainOverride);
                } else if (domainOverride != detectedDomain) {
                    domainMismatch = true;
                    domain = detectedDomain;
                    mismatchNote = buildMismatchNote(domainOverride, detection);
                    log.warn("Domain mismatch: user='{}', detected='{}' — using detected",
                        domainOverride, detectedDomain);
                } else {
                    domain = domainOverride;
                    log.info("Using domain: {}", domain);
                }
            } else {
                domain = detectedDomain;
                log.info("Using domain: {}", domain);
            }

            // Guard: OTHER has no template; fail fast with a helpful message
            if (domain == DomainDetector.BusinessDomain.OTHER) {
                throw new IllegalArgumentException(
                    "Could not determine the business domain from the provided JSON (all scores below threshold). " +
                    "Please select a domain override (e.g. ROOM_RESERVATION, SPA_RESERVATION, GOLF_RESERVATION). " +
                    "Detection scores: " + detection.buildScoreSummary());
            }

            // Step 2: Load generic template for the domain
            GenericXsltTemplate template = genericXsltLoader.loadTemplate(domain);

            // Step 3: Analyze JSON structure
            JsonSchemaAnalysis jsonSchema = jsonSchemaAnalyzer.analyze(rawJson);

            // Step 4: Create field mappings
            List<FieldMapping> mappings = mappingEngine.createMappings(jsonSchema, template, domain);
            log.info("Created {} field mappings", mappings.size());

            // Step 4.5: Pre-compute main loop XPath so the prompt can tell AI what $reservationData is
            String mainLoopXPath = jsonStructureAnalyzer.determineMainLoopXPath(rawJson);
            log.info("Pre-computed main loop XPath for prompt: {}", mainLoopXPath);

            // Step 5: Build adaptation prompt
            String prompt = promptBuilder.buildAdaptationPrompt(rawJson, domain, mainLoopXPath);

            // Step 6: Call AI to generate adapted XSLT
            String adaptedXslt = aiClient.generateXslt(prompt);
            log.info("AI generated adapted XSLT");

            // Step 6.5: Programmatically insert for-each loop with correct XPath based on JSON structure
            // Always call insertForEachLoop — it handles both cases:
            //   (a) AI preserved the comment → replaces comment with correct loop
            //   (b) AI removed comment and added its own loop → removes AI loop, inserts correct one
            log.info("Programmatically inserting for-each loop");
            adaptedXslt = jsonStructureAnalyzer.insertForEachLoop(adaptedXslt, rawJson);
            log.info("For-each loop inserted successfully");
            
            // Step 6.6: Fix common AI errors in generated XSLT
            adaptedXslt = jsonStructureAnalyzer.fixCommonAiErrors(adaptedXslt);
            adaptedXslt = jsonStructureAnalyzer.fixFieldTypeMismatches(adaptedXslt, rawJson);
            adaptedXslt = jsonStructureAnalyzer.fixTimeOnlyDatetimeConcat(adaptedXslt, rawJson);
            if (domain == DomainDetector.BusinessDomain.ROOM_RESERVATION) {
                adaptedXslt = jsonStructureAnalyzer.stripFcnExtensionCalls(adaptedXslt);
            }
            adaptedXslt = jsonStructureAnalyzer.fixDaysFromDurationSingleDate(adaptedXslt);
            log.info("Common AI errors fixed");

            // Step 6.65: Detect missing reservationMessage template — retry AI if absent
            if (!adaptedXslt.contains("<xsl:template name=\"reservationMessage\"")) {
                log.error("CRITICAL: reservationMessage template is missing — AI did not generate it. Retrying with focused prompt.");
                adaptedXslt = retryForMissingReservationMessage(prompt, rawJson);
                adaptedXslt = jsonStructureAnalyzer.insertForEachLoop(adaptedXslt, rawJson);
                adaptedXslt = jsonStructureAnalyzer.fixCommonAiErrors(adaptedXslt);
                adaptedXslt = jsonStructureAnalyzer.fixFieldTypeMismatches(adaptedXslt, rawJson);
                adaptedXslt = jsonStructureAnalyzer.fixTimeOnlyDatetimeConcat(adaptedXslt, rawJson);
                if (domain == DomainDetector.BusinessDomain.ROOM_RESERVATION) {
                    adaptedXslt = jsonStructureAnalyzer.stripFcnExtensionCalls(adaptedXslt);
                }
                adaptedXslt = jsonStructureAnalyzer.fixDaysFromDurationSingleDate(adaptedXslt);
                if (!adaptedXslt.contains("<xsl:template name=\"reservationMessage\"")) {
                    log.error("Retry also produced no reservationMessage template — XSLT will fail at runtime");
                }
            }

            // Step 6.7: Validate field paths against actual JSON structure
            FieldPathValidator.ValidationResult fieldValidation = fieldPathValidator.validateFieldPaths(adaptedXslt, rawJson);
            if (!fieldValidation.isValid()) {
                log.warn("Field path validation failed with {} errors", fieldValidation.getErrors().size());
                
                // Step 6.8: Self-correction - ask AI to fix invalid field paths
                adaptedXslt = selfCorrectFieldPaths(adaptedXslt, fieldValidation.getErrors(), rawJson, prompt);
                if (domain == DomainDetector.BusinessDomain.ROOM_RESERVATION) {
                    adaptedXslt = jsonStructureAnalyzer.stripFcnExtensionCalls(adaptedXslt);
                }
                adaptedXslt = jsonStructureAnalyzer.fixDaysFromDurationSingleDate(adaptedXslt);
                log.info("Self-correction applied to field paths");
                
                // Re-validate after self-correction
                fieldValidation = fieldPathValidator.validateFieldPaths(adaptedXslt, rawJson);
                if (!fieldValidation.isValid()) {
                    log.error("Self-correction failed, {} field path errors remain", fieldValidation.getErrors().size());
                }
            } else {
                log.info("All field paths validated successfully");
            }

            // Step 7: Validate adapted XSLT
            ValidationResult validation = validateAdaptedXslt(adaptedXslt, template);
            log.info("Validation result: {}", validation.isValid());

            // Step 8: Build response
            XsltAdaptationResponse response = new XsltAdaptationResponse();
            response.setAdaptedXslt(adaptedXslt);
            response.setDetectedDomain(detection.getDomain());
            response.setUsedDomain(domain);
            response.setRequestedDomain(domainOverride);
            response.setDomainMismatch(domainMismatch);
            response.setMismatchNote(mismatchNote);
            response.setDetectionScores(detection.getScores());
            response.setMappings(mappings);
            response.setValidation(validation);

            log.info("XSLT adaptation completed for domain: {}", domain);
            return response;

        } catch (Exception e) {
            log.error("Failed to adapt XSLT", e);
            throw new RuntimeException("Failed to adapt XSLT", e);
        }
    }

    /**
     * Validates that the adapted XSLT preserves the structure of the generic template.
     */
    private ValidationResult validateAdaptedXslt(String adaptedXslt, GenericXsltTemplate template) {
        ValidationResult result = new ValidationResult();

        // Check 1: No placeholders remaining
        if (adaptedXslt.contains("{{") || adaptedXslt.contains("}}")) {
            result.setValid(false);
            result.addError("XSLT contains unfilled placeholders");
        }

        // Check 2: Preserves namespace declarations
        if (!adaptedXslt.contains("xmlns:xsl")) {
            result.setValid(false);
            result.addError("XSLT missing namespace declarations");
        }

        // Check 3: Has output method
        if (!adaptedXslt.contains("xsl:output")) {
            result.setValid(false);
            result.addError("XSLT missing output method");
        }

        // Check 4: Has main template
        if (!adaptedXslt.contains("xsl:template")) {
            result.setValid(false);
            result.addError("XSLT missing main template");
        }

        // Check 5: reservationMessage template must be present
        if (!adaptedXslt.contains("<xsl:template name=\"reservationMessage\"")) {
            result.setValid(false);
            result.addError("XSLT missing reservationMessage template — AI failed to generate field mappings");
        }

        return result;
    }

    /**
     * Retries AI generation with an explicit instruction to produce the reservationMessage template.
     * Called when the initial AI output is missing the template entirely.
     */
    private String retryForMissingReservationMessage(String originalPrompt, String rawJson) {
        try {
            String retryPrompt = originalPrompt +
                "\n\n=== CRITICAL RETRY INSTRUCTION ===\n" +
                "Your previous response was REJECTED because it did not contain the <xsl:template name=\"reservationMessage\"> template.\n" +
                "This template is MANDATORY. It must map the source JSON fields to the output structure.\n" +
                "The reservationMessage template MUST:\n" +
                "1. Accept <xsl:param name=\"reservationData\"/> parameter\n" +
                "2. Produce a <map> element containing all reservation fields\n" +
                "3. Use the actual field names from the raw JSON above for all XPath expressions\n" +
                "4. Call helper templates (generateId, generateDate, etc.) as appropriate\n" +
                "DO NOT omit it. DO NOT leave it empty. Generate the complete template now.\n";
            String corrected = aiClient.generateXslt(retryPrompt);
            log.info("Retry completed for missing reservationMessage template");
            return corrected;
        } catch (Exception e) {
            log.error("Retry for missing reservationMessage template failed", e);
            throw new RuntimeException("AI failed to generate reservationMessage template after retry", e);
        }
    }

    /**
     * Self-corrects invalid field paths by asking AI to fix specific errors.
     * 
     * @param adaptedXslt The current XSLT with errors
     * @param errors List of field path validation errors
     * @param rawJson The actual JSON structure
     * @param originalPrompt The original prompt used
     * @return Corrected XSLT
     */
    private String selfCorrectFieldPaths(String adaptedXslt, List<String> errors, String rawJson, String originalPrompt) {
        log.info("Initiating self-correction for {} field path errors", errors.size());
        
        try {
            // Build correction prompt with specific error feedback
            String correctionPrompt = buildCorrectionPrompt(originalPrompt, errors, rawJson);
            
            // Call AI to fix the errors
            String correctedXslt = aiClient.generateXslt(correctionPrompt);
            
            // Apply programmatic fixes to the corrected XSLT
            correctedXslt = jsonStructureAnalyzer.fixCommonAiErrors(correctedXslt);
            correctedXslt = jsonStructureAnalyzer.fixTimeOnlyDatetimeConcat(correctedXslt, rawJson);
            correctedXslt = jsonStructureAnalyzer.fixDaysFromDurationSingleDate(correctedXslt);
            
            log.info("Self-correction completed successfully");
            return correctedXslt;
            
        } catch (Exception e) {
            log.error("Self-correction failed, returning original XSLT", e);
            return adaptedXslt;
        }
    }

    /**
     * Builds a correction prompt with specific error feedback for the AI.
     */
    private String buildCorrectionPrompt(String originalPrompt, List<String> errors, String rawJson) {
        StringBuilder correctionPrompt = new StringBuilder();
        
        correctionPrompt.append("ORIGINAL PROMPT:\n");
        correctionPrompt.append(originalPrompt);
        correctionPrompt.append("\n\n");
        
        correctionPrompt.append("VALIDATION ERRORS - YOU MUST FIX THESE:\n");
        for (String error : errors) {
            correctionPrompt.append("- ").append(error).append("\n");
        }
        correctionPrompt.append("\n");
        
        correctionPrompt.append("ACTUAL JSON STRUCTURE FOR REFERENCE:\n");
        correctionPrompt.append(rawJson);
        correctionPrompt.append("\n\n");
        
        correctionPrompt.append("INSTRUCTIONS:\n");
        correctionPrompt.append("1. Analyze the validation errors above\n");
        correctionPrompt.append("2. Fix ONLY the invalid field paths in the XSLT\n");
        correctionPrompt.append("3. Use the actual JSON structure to find correct field names\n");
        correctionPrompt.append("4. If a field doesn't exist, look for similar field names\n");
        correctionPrompt.append("5. Keep all other XSLT structure unchanged\n");
        correctionPrompt.append("6. Return the complete corrected XSLT\n");
        
        return correctionPrompt.toString();
    }

    /**
     * Builds a human-readable mismatch note when user-selected domain differs from auto-detected.
     */
    private String buildMismatchNote(DomainDetector.BusinessDomain requested,
                                     DomainDetector.DomainDetectionResult detection) {
        StringBuilder note = new StringBuilder();
        note.append("⚠️ DOMAIN MISMATCH DETECTED\n\n");
        note.append(String.format("Selected by user  : %s%n", requested));
        note.append(String.format("Detected by system: %s%n", detection.getDomain()));
        note.append(String.format("Detection method  : %s%n", detection.getDetectionMethod()));
        if (!detection.getMatchedExclusiveFields().isEmpty()) {
            note.append(String.format("Matched fields    : %s%n",
                String.join(", ", detection.getMatchedExclusiveFields())));
        }
        note.append("\nDomain scores:\n");
        note.append(detection.buildScoreSummary());
        note.append("\n\nThe raw JSON does not match the selected domain '")
            .append(requested).append("'.\n");
        note.append("XSLT has been generated for system-detected domain '")
            .append(detection.getDomain()).append("'.\n");
        note.append("Please verify your domain selection or raw JSON payload.");
        return note.toString();
    }

    /**
     * Response DTO for XSLT adaptation.
     */
    @Data
    public static class XsltAdaptationResponse {
        private String adaptedXslt;
        private DomainDetector.BusinessDomain detectedDomain;
        private DomainDetector.BusinessDomain usedDomain;
        private DomainDetector.BusinessDomain requestedDomain;
        private boolean domainMismatch;
        private String mismatchNote;
        private Map<DomainDetector.BusinessDomain, Double> detectionScores;
        private List<FieldMapping> mappings;
        private ValidationResult validation;
    }

    /**
     * Validation result for adapted XSLT.
     */
    @Data
    public static class ValidationResult {
        private boolean valid = true;
        private java.util.List<String> errors = new java.util.ArrayList<>();

        public void addError(String error) {
            this.errors.add(error);
            this.valid = false;
        }
    }
}

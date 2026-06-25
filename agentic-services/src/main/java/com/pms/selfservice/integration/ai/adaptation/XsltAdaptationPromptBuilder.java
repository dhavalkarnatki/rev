package com.pms.selfservice.integration.ai.adaptation;

import com.pms.selfservice.integration.ai.PromptService;
import com.pms.selfservice.integration.ai.domain.DomainDetector;
import com.pms.selfservice.integration.ai.json.JsonSchemaAnalyzer;
import com.pms.selfservice.integration.ai.mapping.MappingEngine;
import com.pms.selfservice.integration.ai.mapping.FieldMapping;
import com.pms.selfservice.integration.ai.xslt.GenericXsltLoader;
import com.pms.selfservice.integration.ai.xslt.GenericXsltTemplate;
import com.pms.selfservice.integration.ai.xslt.JsonSchemaAnalysis;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds prompts for XSLT adaptation using generic templates.
 */
@Slf4j
@Component
public class XsltAdaptationPromptBuilder {

    private final PromptService promptService;
    private final GenericXsltLoader genericXsltLoader;
    private final JsonSchemaAnalyzer jsonSchemaAnalyzer;
    private final MappingEngine mappingEngine;

    public XsltAdaptationPromptBuilder(
        PromptService promptService,
        GenericXsltLoader genericXsltLoader,
        JsonSchemaAnalyzer jsonSchemaAnalyzer,
        MappingEngine mappingEngine
    ) {
        this.promptService = promptService;
        this.genericXsltLoader = genericXsltLoader;
        this.jsonSchemaAnalyzer = jsonSchemaAnalyzer;
        this.mappingEngine = mappingEngine;
    }

    /**
     * Builds the XSLT adaptation prompt with the pre-computed main loop XPath.
     * The loop XPath is injected so the AI knows exactly what $reservationData will point to.
     */
    public String buildAdaptationPrompt(
        String rawJson,
        DomainDetector.BusinessDomain businessDomain,
        String mainLoopXPath
    ) {
        try {
            GenericXsltTemplate template = genericXsltLoader.loadTemplate(businessDomain);
            JsonSchemaAnalysis jsonSchema  = jsonSchemaAnalyzer.analyze(rawJson);
            List<FieldMapping> mappings    = mappingEngine.createMappings(jsonSchema, template, businessDomain);

            // Extract dot-notation context path so we can strip it from field inventory
            String reservationContextPath = extractContextPath(mainLoopXPath);
            log.info("Reservation context path: '{}' (from XPath: {})", reservationContextPath, mainLoopXPath);

            Map<String, String> variables = new HashMap<>();
            variables.put("GENERIC_XSLT_TEMPLATE",     template.getContent());
            variables.put("OUTPUT_SCHEMA_DEFINITION",   template.getFieldMappings().toString());
            variables.put("RAW_JSON_CONTENT",           jsonSchema.getSampleJson());
            variables.put("JSON_SCHEMA_ANALYSIS",       formatJsonSchemaAnalysis(jsonSchema, reservationContextPath));
            variables.put("DOMAIN_RULES",                    template.getDomainRules());
            variables.put("DOMAIN_SPECIFIC_INSTRUCTIONS",    promptService.loadDomainInstructions(businessDomain.name()));
            variables.put("PLACEHOLDER_REQUIREMENTS",        formatPlaceholderRequirements(mappings, reservationContextPath));
            variables.put("CANONICAL_EXAMPLE",               promptService.loadDomainCanonicalExample(businessDomain.name()));
            variables.put("RESERVATION_CONTEXT_XPATH",       mainLoopXPath.isEmpty() ? "$resultXML/fn:map" : mainLoopXPath);

            String promptTemplate = promptService.loadTemplate("templates/xslt-adaptation-template.txt");
            return promptService.renderTemplate(promptTemplate, variables);

        } catch (Exception e) {
            log.error("Failed to build XSLT adaptation prompt", e);
            throw new RuntimeException("Failed to build XSLT adaptation prompt", e);
        }
    }

    /**
     * Backward-compatible overload when mainLoopXPath is not yet known.
     */
    public String buildAdaptationPrompt(String rawJson, DomainDetector.BusinessDomain businessDomain) {
        return buildAdaptationPrompt(rawJson, businessDomain, "");
    }

    /**
     * Extracts the dot-notation reservation context path from the main loop XPath.
     * e.g. "$resultXML/fn:map/fn:map[@key='AUTOTASK']/fn:map[@key='RESERVATION']" → "AUTOTASK.RESERVATION"
     * e.g. "$resultXML/fn:map/fn:array[@key='reservations']/fn:map" → "reservations"
     * e.g. "$resultXML/fn:array/fn:map" → ""
     */
    private String extractContextPath(String mainLoopXPath) {
        if (mainLoopXPath == null || mainLoopXPath.isEmpty()) return "";
        Pattern p = Pattern.compile("(?:fn:map|fn:array)\\[@key='([^']+)'\\]");
        Matcher m = p.matcher(mainLoopXPath);
        List<String> keys = new ArrayList<>();
        while (m.find()) keys.add(m.group(1));
        return String.join(".", keys);
    }

    /**
     * Formats JSON schema analysis as a structured field inventory table.
     * XPaths are shown RELATIVE to $reservationData (reservation context prefix is stripped).
     *
     * @param schema                 The analyzed JSON schema
     * @param reservationContextPath Dot-notation path to the reservation node (e.g. "AUTOTASK.RESERVATION")
     *                               Empty string means $reservationData IS the root node.
     */
    private String formatJsonSchemaAnalysis(JsonSchemaAnalysis schema, String reservationContextPath) {
        StringBuilder sb = new StringBuilder();
        sb.append("Root Type: ").append(schema.getRootType()).append("\n");
        if (!reservationContextPath.isEmpty()) {
            sb.append("Reservation context: ").append(reservationContextPath)
              .append(" (paths below are relative to this node)\n");
        }
        sb.append("\n");

        Map<String, String> types   = schema.getFieldTypes()   != null ? schema.getFieldTypes()   : Collections.emptyMap();
        Map<String, String> samples = schema.getSampleValues() != null ? schema.getSampleValues() : Collections.emptyMap();
        Map<String, String> dates   = schema.getDateFormats()  != null ? schema.getDateFormats()  : Collections.emptyMap();

        String prefix = reservationContextPath.isEmpty() ? "" : reservationContextPath + ".";

        sb.append("## Source Field Inventory (all XPaths are relative to $reservationData)\n");
        sb.append("CRITICAL: Use ONLY these XPath expressions. DO NOT invent field names.\n\n");
        sb.append("| Relative Field | Type | Sample Value | XPath (use exactly as shown) | Date Hint |\n");
        sb.append("|---|---|---|---|---|\n");

        List<String> sortedFields = new ArrayList<>(schema.getFieldNames());
        Collections.sort(sortedFields);

        for (String fullPath : sortedFields) {
            // Determine path relative to $reservationData
            String relativePath;
            if (prefix.isEmpty()) {
                relativePath = fullPath;
            } else if (fullPath.startsWith(prefix)) {
                relativePath = fullPath.substring(prefix.length());
            } else {
                continue; // field is above the reservation context — not accessible from $reservationData
            }
            if (relativePath.isEmpty()) continue; // skip the context node itself

            String type     = types.getOrDefault(fullPath, "STRING");
            String sample   = samples.getOrDefault(fullPath, "");
            String xpath    = buildRelativeXPath(relativePath, type);
            String date     = dates.getOrDefault(fullPath, "");
            String dateHint = "";
            if (!date.isEmpty()) {
                switch (date) {
                    case "DD/MM/YYYY":  dateHint = "use formatToISO8601"; break;
                    case "YYYY-MM-DD":  dateHint = "concat(value,'T00:00:00.000Z')"; break;
                    case "FULL_ISO":    dateHint = "use value directly"; break;
                    default:            dateHint = date;
                }
            }
            sb.append("| ").append(relativePath)
              .append(" | ").append(type)
              .append(" | ").append(sample)
              .append(" | ").append(xpath)
              .append(" | ").append(dateHint)
              .append(" |\n");
        }

        // Show array paths stripped of the context prefix
        List<String> relativeArrayPaths = new ArrayList<>();
        for (String ap : schema.getArrayPaths()) {
            if (prefix.isEmpty()) {
                relativeArrayPaths.add(ap);
            } else if (ap.startsWith(prefix)) {
                String rel = ap.substring(prefix.length());
                if (!rel.isEmpty()) relativeArrayPaths.add(rel);
            }
        }
        if (!relativeArrayPaths.isEmpty()) {
            sb.append("\n## Array Paths inside $reservationData (for inner xsl:for-each loops)\n");
            for (String ap : relativeArrayPaths) {
                sb.append("- ").append(ap).append("\n");
            }
        }
        return sb.toString();
    }

    /**
     * Builds a correct fn:* XPath from a relative dot-notation path and its leaf type.
     * The path is already relative to $reservationData.
     */
    private String buildRelativeXPath(String relativePath, String leafType) {
        String[] parts = relativePath.split("\\.");
        StringBuilder xpath = new StringBuilder();
        for (int i = 0; i < parts.length - 1; i++) {
            xpath.append("fn:map[@key='").append(parts[i]).append("']/");
        }
        String leafKey = parts[parts.length - 1];
        switch (leafType.toUpperCase()) {
            case "NUMBER":  xpath.append("fn:number[@key='").append(leafKey).append("']");  break;
            case "BOOLEAN": xpath.append("fn:boolean[@key='").append(leafKey).append("']"); break;
            case "ARRAY":   xpath.append("fn:array[@key='").append(leafKey).append("']");   break;
            case "OBJECT":  xpath.append("fn:map[@key='").append(leafKey).append("']");     break;
            default:        xpath.append("fn:string[@key='").append(leafKey).append("']");  break;
        }
        return xpath.toString();
    }

    /**
     * @deprecated Use formatJsonSchemaAnalysis(schema, reservationContextPath) instead.
     */
    @Deprecated
    private String formatJsonSchemaAnalysis(JsonSchemaAnalysis schema) {
        return formatJsonSchemaAnalysis(schema, "");
    }

    /**
     * Formats placeholder requirements as a mapping table with correct XPath expressions.
     * XPaths shown are relative to $reservationData (reservation context prefix already stripped).
     */
    private String formatPlaceholderRequirements(List<FieldMapping> mappings, String reservationContextPath) {
        StringBuilder sb = new StringBuilder();

        sb.append("## Pre-Computed Field Mappings\n");
        sb.append("CRITICAL: For HIGH CONFIDENCE mappings below, copy the XPath EXACTLY as shown.\n\n");
        sb.append("| Target Placeholder | Confidence | Correct XPath to use |\n");
        sb.append("|---|---|---|\n");

        mappings.stream()
            .filter(FieldMapping::isConfident)
            .forEach(m -> sb.append("| ").append(m.getPlaceholderName())
                .append(" | HIGH (").append(String.format("%.0f", m.getConfidenceScore() * 100)).append("%) | ")
                .append(m.getGeneratedXPath()).append(" |\n"));

        mappings.stream()
            .filter(m -> m.getStatus() == FieldMapping.MappingStatus.UNCERTAIN)
            .forEach(m -> sb.append("| ").append(m.getPlaceholderName())
                .append(" | UNCERTAIN (").append(String.format("%.0f", m.getConfidenceScore() * 100)).append("%) | ")
                .append(m.getGeneratedXPath()).append(" (verify against field inventory above) |\n"));

        long unmappedCount = mappings.stream().filter(m -> !m.isMapped()).count();
        if (unmappedCount > 0) {
            sb.append("\n## Unmapped Placeholders (find in Source Field Inventory above)\n");
            mappings.stream()
                .filter(m -> !m.isMapped())
                .forEach(m -> sb.append("- ").append(m.getPlaceholderName()).append("\n"));
        }

        return sb.toString();
    }

    /**
     * @deprecated Use formatPlaceholderRequirements(mappings, reservationContextPath) instead.
     */
    @Deprecated
    private String formatPlaceholderRequirements(List<FieldMapping> mappings) {
        return formatPlaceholderRequirements(mappings, "");
    }
}

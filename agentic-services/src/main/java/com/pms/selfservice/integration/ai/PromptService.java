package com.pms.selfservice.integration.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.domain.model.AgentContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Service for loading and rendering prompt templates from external files.
 * This allows prompts to be maintained separately from code and enables
 * easier updates, versioning, and A/B testing.
 */
@Slf4j
@Service
public class PromptService {

    private static final String PROMPTS_BASE_PATH = "prompts/";
    private final ObjectMapper objectMapper;

    public PromptService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Loads a prompt template file from the classpath.
     */
    public String loadTemplate(String templatePath) {
        try {
            ClassPathResource resource = new ClassPathResource(PROMPTS_BASE_PATH + templatePath);
            return resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("Failed to load prompt template: {}", templatePath, e);
            throw new RuntimeException("Failed to load prompt template: " + templatePath, e);
        }
    }

    /**
     * Loads system instructions.
     */
    public String loadSystemInstructions() {
        StringBuilder sb = new StringBuilder();
        sb.append(loadTemplate("system/common-instructions.txt")).append("\n\n");
        sb.append(loadTemplate("system/role-definitions.txt")).append("\n\n");
        return sb.toString();
    }

    /**
     * Loads output format schema.
     */
    public String loadOutputFormats() {
        return loadTemplate("system/output-formats.txt");
    }

    /**
     * Loads XSLT rules.
     */
    public String loadXsltRules() {
        return loadTemplate("system/xslt-rules.txt");
    }

    /**
     * Loads JSON output rules.
     */
    public String loadJsonOutputRules() {
        return loadTemplate("system/json-output-rules.txt");
    }

    /**
     * Loads canonical XML example.
     */
    public String loadCanonicalXmlExample() {
        return loadTemplate("examples/canonical-xml-example.txt");
    }

    /**
     * Loads canonical JSON example.
     */
    public String loadCanonicalJsonExample() {
        return loadTemplate("examples/canonical-json-example.txt");
    }

    /**
     * Renders a template with variable substitution.
     * Uses simple {{variable}} syntax replacement.
     */
    public String renderTemplate(String template, Map<String, String> variables) {
        String result = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            String value = entry.getValue() != null ? entry.getValue() : "";
            result = result.replace(placeholder, value);
        }
        return result;
    }

    /**
     * Builds the analysis prompt from template.
     */
    public String getAnalysisPrompt(AgentContext ctx, ObjectMapper mapper) {
        String template = loadTemplate("templates/analysis-template.txt");
        
        Map<String, String> variables = new HashMap<>();
        variables.put("SYSTEM_INSTRUCTIONS", loadSystemInstructions());
        variables.put("ROLE_DEFINITIONS", loadTemplate("system/role-definitions.txt"));
        variables.put("CANONICAL_EXAMPLE", loadCanonicalXmlExample());
        variables.put("OUTPUT_FORMAT_SCHEMA", loadOutputFormats());
        variables.put("SOURCE_XML_RULES", loadTemplate("system/xslt-rules.txt"));
        
        variables.put("SUBMISSION_ID", ctx.getSubmissionId());
        variables.put("PROPERTY_NAME", ctx.getPropertyName());
        variables.put("PROPERTY_CODE", ctx.getPropertyCode());
        variables.put("PMS_TYPE", ctx.getPmsType() != null ? ctx.getPmsType().toString() : "");
        variables.put("CONNECTIVITY_METHOD", ctx.getConnectivityMethod() != null ? ctx.getConnectivityMethod().toString() : "");
        variables.put("INPUT_FORMAT", ctx.getInputFormat() != null ? ctx.getInputFormat().toString() : "");
        variables.put("DATA_TYPES", ctx.getDataTypes() != null ? ctx.getDataTypes().toString() : "");
        variables.put("FREQUENCY", ctx.getFrequency() != null ? ctx.getFrequency().toString() : "");
        
        if (ctx.getOutputTemplateContent() != null) {
            variables.put("OUTPUT_TEMPLATE", "true");
            variables.put("OUTPUT_TEMPLATE_FILENAME", ctx.getOutputTemplateFileName());
            variables.put("OUTPUT_TEMPLATE_CONTENT", 
                ctx.getOutputTemplateContent().substring(0, Math.min(3000, ctx.getOutputTemplateContent().length())));
        }
        
        if (ctx.getReferenceXsltContent() != null) {
            variables.put("REFERENCE_XSLT", "true");
            variables.put("REFERENCE_XSLT_FILENAME", ctx.getReferenceXsltFileName());
            variables.put("REFERENCE_XSLT_CONTENT",
                ctx.getReferenceXsltContent().substring(0, Math.min(5000, ctx.getReferenceXsltContent().length())));
        }
        
        if (ctx.getSampleContent() != null) {
            variables.put("SAMPLE_CONTENT",
                ctx.getSampleContent().substring(0, Math.min(1500, ctx.getSampleContent().length())));
        }
        
        // Tool results
        StringBuilder toolResults = new StringBuilder();
        ctx.getToolResults().forEach((toolName, result) -> {
            toolResults.append("## ").append(toolName).append(" Result\n");
            try {
                toolResults.append(mapper.writerWithDefaultPrettyPrinter().writeValueAsString(result));
            } catch (Exception e) {
                toolResults.append(result.toString());
            }
            toolResults.append("\n");
        });
        variables.put("TOOL_RESULTS", toolResults.toString());
        
        return renderTemplate(template, variables);
    }

    /**
     * Builds the XSLT-only prompt from template.
     */
    public String getXsltPrompt(AgentContext ctx) {
        String template = loadTemplate("templates/xslt-only-template.txt");
        
        Map<String, String> variables = new HashMap<>();
        variables.put("XSLT_RULES", loadXsltRules());
        variables.put("SOURCE_XML_RULES", loadTemplate("system/xslt-rules.txt"));
        
        boolean isJsonTemplate = ctx.getOutputTemplateType() == AgentContext.OutputTemplateType.JSON;
        if (isJsonTemplate) {
            variables.put("IS_JSON_TEMPLATE", "true");
            variables.put("JSON_OUTPUT_RULES", loadJsonOutputRules());
            variables.put("CANONICAL_EXAMPLE", loadCanonicalJsonExample());
        } else {
            variables.put("CANONICAL_EXAMPLE", loadCanonicalXmlExample());
        }
        
        if (ctx.getReferenceXsltContent() != null) {
            variables.put("REFERENCE_XSLT", "true");
            variables.put("REFERENCE_XSLT_CONTENT",
                ctx.getReferenceXsltContent().substring(0, Math.min(10000, ctx.getReferenceXsltContent().length())));
        }
        
        if (ctx.getOutputTemplateContent() != null) {
            variables.put("OUTPUT_TEMPLATE", "true");
            variables.put("OUTPUT_TEMPLATE_CONTENT",
                ctx.getOutputTemplateContent().substring(0, Math.min(12000, ctx.getOutputTemplateContent().length())));
        }
        
        if (ctx.getSampleContent() != null) {
            variables.put("SAMPLE_CONTENT",
                ctx.getSampleContent().substring(0, Math.min(8000, ctx.getSampleContent().length())));
        }
        
        return renderTemplate(template, variables);
    }

    /**
     * Builds the JSON repair prompt from template.
     */
    public String getRepairPrompt(String invalidJson) {
        String template = loadTemplate("templates/repair-template.txt");
        
        Map<String, String> variables = new HashMap<>();
        variables.put("OUTPUT_FORMAT_SCHEMA", loadOutputFormats());
        variables.put("INVALID_JSON", invalidJson != null ? invalidJson : "");
        
        return renderTemplate(template, variables);
    }

    /**
     * Loads domain-specific rules for XSLT adaptation.
     */
    public String loadDomainRules(String domain) {
        String ruleFile = "system/" + domain.toLowerCase() + "-rules.txt";
        try {
            return loadTemplate(ruleFile);
        } catch (Exception e) {
            log.warn("Domain rules file not found: {}, using generic rules", ruleFile);
            return loadTemplate("system/xslt-rules.txt");
        }
    }

    /**
     * Loads the XSLT adaptation template.
     */
    public String loadXsltAdaptationTemplate() {
        return loadTemplate("templates/xslt-adaptation-template.txt");
    }

    /**
     * Loads domain-specific step-by-step adaptation instructions.
     * Returns empty string if no file exists for the domain — safe fallback for all domains.
     */
    public String loadDomainInstructions(String domain) {
        String instructionsFile = "generic-xslt/" + domain.toLowerCase().replace('_', '-') + "/domain-instructions.txt";
        try {
            return loadTemplate(instructionsFile);
        } catch (Exception e) {
            log.debug("Domain instructions not found for domain '{}': {} — using empty instructions", domain, instructionsFile);
            return "";
        }
    }

    /**
     * Loads domain-specific canonical example.
     */
    public String loadDomainCanonicalExample(String domain) {
        String exampleFile = "generic-xslt/" + domain.toLowerCase().replace('_', '-') + "/canonical-example.json";
        try {
            return loadTemplate(exampleFile);
        } catch (Exception e) {
            log.warn("Domain canonical example not found: {}, using generic example", exampleFile);
            return loadTemplate("examples/canonical-json-example.txt");
        }
    }
}

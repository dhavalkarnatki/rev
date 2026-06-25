package com.pms.selfservice.integration.ai.xslt;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.integration.ai.domain.DomainDetector;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads generic XSLT templates and associated configuration for different business domains.
 */
@Slf4j
@Service
public class GenericXsltLoader {

    private static final String GENERIC_XSLT_BASE_PATH = "prompts/generic-xslt/";
    private final ObjectMapper objectMapper;

    public GenericXsltLoader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Loads the generic XSLT template for a specific business domain.
     */
    public GenericXsltTemplate loadTemplate(DomainDetector.BusinessDomain domain) {
        String domainName = getDomainFolder(domain);
        String templatePath = GENERIC_XSLT_BASE_PATH + domainName + "/generic-template.xml";
        String mappingsPath = GENERIC_XSLT_BASE_PATH + domainName + "/field-mappings.yml";
        String rulesPath = GENERIC_XSLT_BASE_PATH + domainName + "/domain-rules.txt";

        try {
            String template = loadClasspathResource(templatePath);
            Map<String, Object> mappings = loadYamlAsJson(mappingsPath);
            String rules = loadClasspathResource(rulesPath);

            log.info("Loaded generic XSLT template for domain: {}", domainName);
            return new GenericXsltTemplate(template, mappings, rules);

        } catch (IOException e) {
            log.error("Failed to load generic XSLT template for domain: {}", domainName, e);
            throw new RuntimeException("Failed to load generic XSLT template for domain: " + domainName, e);
        }
    }

    /**
     * Loads a text resource from classpath.
     */
    private String loadClasspathResource(String path) throws IOException {
        ClassPathResource resource = new ClassPathResource(path);
        return resource.getContentAsString(StandardCharsets.UTF_8);
    }

    /**
     * Loads a YAML resource from classpath and converts it to a Map.
     * Since YAMLMapper is not available, we parse it as JSON using Jackson.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> loadYamlAsJson(String path) throws IOException {
        ClassPathResource resource = new ClassPathResource(path);
        String yamlContent = loadClasspathResource(path);
        
        // Simple YAML to JSON conversion for our use case
        // For production, consider adding jackson-dataformat-yaml dependency
        return parseSimpleYaml(yamlContent);
    }

    /**
     * Simple YAML parser for field-mappings.yml structure.
     * This is a simplified implementation that handles the specific structure we need.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseSimpleYaml(String yaml) {
        Map<String, Object> result = new HashMap<>();
        String[] lines = yaml.split("\n");
        
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("fields:")) {
                result.put("fields", parseYamlArray(lines, "fields"));
            } else if (trimmed.startsWith("array_paths:")) {
                result.put("array_paths", parseYamlObject(lines, "array_paths"));
            }
        }
        
        return result;
    }

    private java.util.List<Map<String, Object>> parseYamlArray(String[] lines, String key) {
        java.util.List<Map<String, Object>> list = new java.util.ArrayList<>();
        boolean inArray = false;
        Map<String, Object> current = null;
        
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith(key + ":")) {
                inArray = true;
                continue;
            }
            if (inArray) {
                if (trimmed.startsWith("- path:")) {
                    if (current != null) list.add(current);
                    current = new HashMap<>();
                    current.put("path", trimmed.substring(8).trim());
                } else if (trimmed.startsWith("  type:") && current != null) {
                    current.put("type", trimmed.substring(7).trim());
                } else if (trimmed.startsWith("  required:") && current != null) {
                    current.put("required", Boolean.parseBoolean(trimmed.substring(11).trim()));
                } else if (trimmed.startsWith("  semantic_keywords:") && current != null) {
                    current.put("semantic_keywords", parseListValue(trimmed.substring(20).trim()));
                }
            }
        }
        if (current != null) list.add(current);
        return list;
    }

    private Map<String, Object> parseYamlObject(String[] lines, String key) {
        Map<String, Object> result = new HashMap<>();
        boolean inObject = false;
        
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith(key + ":")) {
                inObject = true;
                continue;
            }
            if (inObject && trimmed.isEmpty()) {
                break;
            }
        }
        return result;
    }

    private java.util.List<String> parseListValue(String value) {
        // Remove brackets and split by comma
        value = value.replace("[", "").replace("]", "").replace("\"", "");
        String[] parts = value.split(",");
        java.util.List<String> result = new java.util.ArrayList<>();
        for (String part : parts) {
            if (!part.trim().isEmpty()) {
                result.add(part.trim());
            }
        }
        return result;
    }

    /**
     * Resolves the resource folder name for a domain.
     * Most domains follow the pattern ENUM_NAME → enum-name (lowercase + underscore→hyphen).
     * Exceptions (like GOLF which lives in golf-reservation/) are handled here.
     */
    private String getDomainFolder(DomainDetector.BusinessDomain domain) {
        switch (domain) {
            case GOLF_RESERVATION: return "golf-reservation";
            case OTHER: throw new IllegalArgumentException(
                "No generic template exists for domain OTHER. Provide a domainOverride parameter.");
            default: return domain.name().toLowerCase().replace('_', '-');
        }
    }

    /**
     * Checks if a generic template exists for a domain.
     */
    public boolean templateExists(DomainDetector.BusinessDomain domain) {
        String domainName;
        try {
            domainName = getDomainFolder(domain);
        } catch (IllegalArgumentException e) {
            return false;
        }
        String templatePath = GENERIC_XSLT_BASE_PATH + domainName + "/generic-template.xml";
        try {
            ClassPathResource resource = new ClassPathResource(templatePath);
            return resource.exists();
        } catch (Exception e) {
            return false;
        }
    }
}

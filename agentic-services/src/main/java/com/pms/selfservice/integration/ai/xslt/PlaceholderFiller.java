package com.pms.selfservice.integration.ai.xslt;

import com.pms.selfservice.integration.ai.mapping.FieldMapping;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Fills placeholders in generic XSLT templates with actual XPath expressions.
 */
@Slf4j
@Component
public class PlaceholderFiller {

    /**
     * Fills placeholders in the template with values from the mapping.
     */
    public String fillPlaceholders(GenericXsltTemplate template, Map<String, String> placeholderValues) {
        String result = template.getContent();
        
        for (Map.Entry<String, String> entry : placeholderValues.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            String value = entry.getValue() != null ? entry.getValue() : "{{TODO: " + entry.getKey() + "}}";
            result = result.replace(placeholder, value);
        }
        
        return result;
    }

    /**
     * Fills placeholders based on field mappings.
     */
    public String fillPlaceholdersFromMappings(GenericXsltTemplate template, java.util.List<FieldMapping> mappings) {
        Map<String, String> placeholderValues = new java.util.HashMap<>();
        
        for (FieldMapping mapping : mappings) {
            String placeholderName = mapping.getPlaceholderName();
            String xpath = mapping.getGeneratedXPath();
            
            if (xpath != null && !xpath.isEmpty()) {
                placeholderValues.put(placeholderName, xpath);
            } else {
                placeholderValues.put(placeholderName, "{{TODO: " + placeholderName + " - unmapped}}");
            }
        }
        
        return fillPlaceholders(template, placeholderValues);
    }

    /**
     * Validates that all placeholders have been filled.
     */
    public boolean validateAllPlaceholdersFilled(String filledTemplate) {
        return !filledTemplate.contains("{{") || !filledTemplate.contains("}}");
    }

    /**
     * Extracts unfilled placeholders from template.
     */
    public java.util.Set<String> extractUnfilledPlaceholders(String template) {
        java.util.Set<String> unfilled = new java.util.HashSet<>();
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\{\\{([^}]+)\\}\\}");
        java.util.regex.Matcher matcher = pattern.matcher(template);
        
        while (matcher.find()) {
            unfilled.add(matcher.group(1));
        }
        
        return unfilled;
    }
}

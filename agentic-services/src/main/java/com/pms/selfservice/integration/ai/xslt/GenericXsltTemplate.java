package com.pms.selfservice.integration.ai.xslt;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Represents a generic XSLT template with associated configuration.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GenericXsltTemplate {
    
    private String content;  // The XSLT template content with placeholders
    private Map<String, Object> fieldMappings;  // Field mappings from YAML
    private String domainRules;  // Domain-specific rules text
}

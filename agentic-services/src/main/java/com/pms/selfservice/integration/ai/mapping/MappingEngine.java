package com.pms.selfservice.integration.ai.mapping;

import com.pms.selfservice.integration.ai.domain.DomainDetector;
import com.pms.selfservice.integration.ai.json.JsonSchemaAnalyzer;
import com.pms.selfservice.integration.ai.xslt.GenericXsltTemplate;
import com.pms.selfservice.integration.ai.xslt.JsonSchemaAnalysis;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Creates field mappings between JSON fields and XSLT placeholders using semantic similarity.
 */
@Slf4j
@Component
public class MappingEngine {

    private final JsonSchemaAnalyzer jsonSchemaAnalyzer;

    public MappingEngine(JsonSchemaAnalyzer jsonSchemaAnalyzer) {
        this.jsonSchemaAnalyzer = jsonSchemaAnalyzer;
    }

    /**
     * Creates mappings between JSON fields and XSLT placeholders.
     */
    public List<FieldMapping> createMappings(
        JsonSchemaAnalysis jsonSchema,
        GenericXsltTemplate template,
        DomainDetector.BusinessDomain businessDomain
    ) {
        List<FieldMapping> mappings = new ArrayList<>();
        Map<String, Object> fieldMappingsConfig = template.getFieldMappings();
        
        // Extract placeholder requirements from configuration
        List<Map<String, Object>> fields = (List<Map<String, Object>>) fieldMappingsConfig.get("fields");
        
        for (Map<String, Object> fieldConfig : fields) {
            String path = (String) fieldConfig.get("path");
            List<String> semanticKeywords = (List<String>) fieldConfig.get("semantic_keywords");
            
            if (semanticKeywords != null && !semanticKeywords.isEmpty()) {
                FieldMapping mapping = findBestMatch(jsonSchema, path, semanticKeywords);
                mappings.add(mapping);
            }
        }
        
        // Add array path mappings
        addArrayPathMappings(jsonSchema, fieldMappingsConfig, mappings);
        
        log.info("Created {} field mappings for domain {}", mappings.size(), businessDomain);
        return mappings;
    }

    /**
     * Finds the best matching field in JSON for a given placeholder using semantic similarity.
     */
    private FieldMapping findBestMatch(
        JsonSchemaAnalysis jsonSchema,
        String targetPath,
        List<String> semanticKeywords
    ) {
        String placeholderName = convertPathToPlaceholderName(targetPath);
        FieldMapping bestMatch = new FieldMapping(placeholderName);
        
        double bestScore = 0.0;
        String bestJsonPath = "";
        
        for (String jsonPath : jsonSchema.getFieldNames()) {
            double score = calculateSemanticScore(jsonPath, semanticKeywords);
            
            if (score > bestScore) {
                bestScore = score;
                bestJsonPath = jsonPath;
            }
        }
        
        if (bestScore > 0.3) {
            bestMatch.setSourceJsonPath(bestJsonPath);
            bestMatch.setTargetXsltPath(targetPath);
            bestMatch.setGeneratedXPath(buildCorrectXPath(bestJsonPath, jsonSchema.getFieldTypes()));
            bestMatch.setConfidenceScore(bestScore);
            bestMatch.setSemanticKeywords(semanticKeywords);
            
            if (bestScore >= 0.7) {
                bestMatch.setStatus(FieldMapping.MappingStatus.CONFIDENT);
            } else {
                bestMatch.setStatus(FieldMapping.MappingStatus.UNCERTAIN);
            }
        } else {
            bestMatch.setStatus(FieldMapping.MappingStatus.UNMAPPED);
        }
        
        return bestMatch;
    }

    /**
     * Calculates semantic similarity score between JSON path and keywords.
     */
    private double calculateSemanticScore(String jsonPath, List<String> keywords) {
        String normalizedPath = jsonPath.toLowerCase();
        double score = 0.0;
        
        for (String keyword : keywords) {
            String normalizedKeyword = keyword.toLowerCase().replace("_", "").replace("-", "");
            
            if (normalizedPath.contains(normalizedKeyword)) {
                score += 0.5;
            }
            
            // Exact match bonus
            if (normalizedPath.equals(normalizedKeyword)) {
                score += 0.5;
            }
            
            // Partial word match
            String[] pathParts = normalizedPath.split("\\.");
            for (String part : pathParts) {
                if (part.equals(normalizedKeyword)) {
                    score += 0.3;
                }
            }
        }
        
        return Math.min(score, 1.0);
    }

    /**
     * Builds a correct XPath expression for a dot-notation JSON path using actual field types.
     * Produces relative paths (no $resultXML prefix) suitable for use inside reservationMessage template.
     */
    private String buildCorrectXPath(String jsonPath, Map<String, String> fieldTypes) {
        if (jsonPath == null || jsonPath.isEmpty()) return "''";
        String[] parts = jsonPath.split("\\.");
        StringBuilder xpath = new StringBuilder();

        for (int i = 0; i < parts.length - 1; i++) {
            xpath.append("fn:map[@key='").append(parts[i]).append("']/");
        }

        String leafKey  = parts[parts.length - 1];
        String leafType = (fieldTypes != null) ? fieldTypes.getOrDefault(jsonPath, "STRING") : "STRING";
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
     * Converts target path to placeholder name.
     */
    private String convertPathToPlaceholderName(String path) {
        // Convert path like "roomStays.checkInDate" to "SOURCE_CHECK_IN_DATE_PATH"
        String[] parts = path.split("\\.");
        StringBuilder placeholder = new StringBuilder("SOURCE_");
        
        for (String part : parts) {
            placeholder.append(part.toUpperCase().replace(".", "_"));
            placeholder.append("_");
        }
        
        placeholder.append("PATH");
        return placeholder.toString();
    }

    /**
     * @deprecated Use buildCorrectXPath(jsonPath, fieldTypes) instead.
     * Kept for backward compatibility — delegates to buildCorrectXPath with no type info.
     */
    @Deprecated
    private String convertJsonPathToXPath(String jsonPath) {
        return buildCorrectXPath(jsonPath, null);
    }

    /**
     * Adds array path mappings for detecting arrays in JSON.
     */
    private void addArrayPathMappings(
        JsonSchemaAnalysis jsonSchema,
        Map<String, Object> fieldMappingsConfig,
        List<FieldMapping> mappings
    ) {
        Map<String, Object> arrayPathsConfig = (Map<String, Object>) fieldMappingsConfig.get("array_paths");
        
        if (arrayPathsConfig != null) {
            for (Map.Entry<String, Object> entry : arrayPathsConfig.entrySet()) {
                String arrayName = entry.getKey();
                Map<String, Object> arrayConfig = (Map<String, Object>) entry.getValue();
                List<String> keywords = (List<String>) arrayConfig.get("semantic_keywords");
                
                String placeholderName = "SOURCE_" + arrayName.toUpperCase() + "_ARRAY_PATH";
                FieldMapping mapping = findBestMatch(jsonSchema, arrayName, keywords);
                mapping.setPlaceholderName(placeholderName);
                
                // For arrays, use xsl:for-each, not fn:string
                if (mapping.isMapped()) {
                    String xpath = convertJsonPathToArrayXPath(mapping.getSourceJsonPath());
                    mapping.setGeneratedXPath(xpath);
                }
                
                mappings.add(mapping);
            }
        }
    }

    /**
     * Converts a JSON dot-notation path to an XPath for iterating array elements.
     * e.g. "data.reservations" → "fn:map[@key='data']/fn:array[@key='reservations']/fn:map"
     */
    private String convertJsonPathToArrayXPath(String jsonPath) {
        String[] parts = jsonPath.split("\\.");
        StringBuilder xpath = new StringBuilder();
        for (int i = 0; i < parts.length - 1; i++) {
            xpath.append("fn:map[@key='").append(parts[i]).append("']/");
        }
        xpath.append("fn:array[@key='").append(parts[parts.length - 1]).append("']/fn:map");
        return xpath.toString();
    }

    /**
     * Applies business-specific mapping rules.
     */
    public List<FieldMapping> applyBusinessRules(
        List<FieldMapping> mappings,
        DomainDetector.BusinessDomain businessDomain
    ) {
        // Domain-specific rule applications can be added here
        // For now, return mappings as-is
        return mappings;
    }

    /**
     * Filters mappings by confidence threshold.
     */
    public List<FieldMapping> filterByConfidence(List<FieldMapping> mappings, double threshold) {
        return mappings.stream()
            .filter(m -> m.getConfidenceScore() >= threshold)
            .collect(Collectors.toList());
    }

    /**
     * Gets unmapped placeholders.
     */
    public List<FieldMapping> getUnmappedPlaceholders(List<FieldMapping> mappings) {
        return mappings.stream()
            .filter(m -> !m.isMapped())
            .collect(Collectors.toList());
    }

    /**
     * Gets uncertain mappings that need verification.
     */
    public List<FieldMapping> getUncertainMappings(List<FieldMapping> mappings) {
        return mappings.stream()
            .filter(m -> m.getStatus() == FieldMapping.MappingStatus.UNCERTAIN)
            .collect(Collectors.toList());
    }
}

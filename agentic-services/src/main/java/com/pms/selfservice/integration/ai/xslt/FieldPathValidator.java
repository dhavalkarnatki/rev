package com.pms.selfservice.integration.ai.xslt;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates AI-generated XPath field paths against actual JSON structure.
 * Ensures that field paths referenced in XSLT actually exist in the source JSON.
 */
@Component
public class FieldPathValidator {
    private static final Logger log = LoggerFactory.getLogger(FieldPathValidator.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Validates all field paths in XSLT against actual JSON structure.
     * 
     * @param xslt The generated XSLT containing field paths
     * @param rawJson The actual raw JSON to validate against
     * @return ValidationResult containing validation status and errors
     */
    public ValidationResult validateFieldPaths(String xslt, String rawJson) {
        log.info("Validating field paths in XSLT against JSON structure");
        
        try {
            JsonNode jsonRoot = objectMapper.readTree(rawJson);
            List<String> extractedPaths = extractFieldPathsFromXslt(xslt);
            List<String> errors = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            
            for (String path : extractedPaths) {
                PathValidationResult result = validateSinglePath(path, jsonRoot);
                if (!result.isValid()) {
                    errors.add(result.getError());
                } else if (result.isWarning()) {
                    warnings.add(result.getWarning());
                }
            }
            
            boolean isValid = errors.isEmpty();
            log.info("Field path validation complete: {} valid, {} errors, {} warnings", 
                    extractedPaths.size() - errors.size(), errors.size(), warnings.size());
            
            return new ValidationResult(isValid, errors, warnings);
            
        } catch (Exception e) {
            log.error("Error during field path validation", e);
            return new ValidationResult(false, List.of("Validation failed: " + e.getMessage()), List.of());
        }
    }

    /**
     * Extracts field paths from XSLT content.
     * Matches patterns like fn:string[@key='fieldName'] and fn:number[@key='fieldName']
     */
    private List<String> extractFieldPathsFromXslt(String xslt) {
        List<String> paths = new ArrayList<>();
        
        // Pattern for fn:string[@key='fieldName']
        Pattern stringPattern = Pattern.compile("fn:string\\[@key='([^']+)'\\]");
        Matcher stringMatcher = stringPattern.matcher(xslt);
        while (stringMatcher.find()) {
            paths.add(stringMatcher.group(1));
        }
        
        // Pattern for fn:number[@key='fieldName']
        Pattern numberPattern = Pattern.compile("fn:number\\[@key='([^']+)'\\]");
        Matcher numberMatcher = numberPattern.matcher(xslt);
        while (numberMatcher.find()) {
            paths.add(numberMatcher.group(1));
        }
        
        // Pattern for fn:map[@key='fieldName']
        Pattern mapPattern = Pattern.compile("fn:map\\[@key='([^']+)'\\]");
        Matcher mapMatcher = mapPattern.matcher(xslt);
        while (mapMatcher.find()) {
            paths.add(mapMatcher.group(1));
        }
        
        // Pattern for fn:array[@key='fieldName']
        Pattern arrayPattern = Pattern.compile("fn:array\\[@key='([^']+)'\\]");
        Matcher arrayMatcher = arrayPattern.matcher(xslt);
        while (arrayMatcher.find()) {
            paths.add(arrayMatcher.group(1));
        }
        
        log.debug("Extracted {} field paths from XSLT", paths.size());
        return paths;
    }

    /**
     * Validates a single field path against JSON structure.
     * Checks if the field exists at any level in the JSON.
     */
    private PathValidationResult validateSinglePath(String fieldName, JsonNode jsonRoot) {
        // Check if field exists anywhere in the JSON structure
        boolean exists = fieldExistsInJson(fieldName, jsonRoot);
        
        if (exists) {
            return new PathValidationResult(true, null, null);
        } else {
            // Try to find similar field names for helpful error message
            String similarField = findSimilarField(fieldName, jsonRoot);
            String errorMsg = similarField != null 
                    ? "Field '" + fieldName + "' not found in JSON. Did you mean '" + similarField + "'?"
                    : "Field '" + fieldName + "' not found in JSON structure";
            return new PathValidationResult(false, errorMsg, null);
        }
    }

    /**
     * Recursively checks if a field exists anywhere in the JSON structure.
     */
    private boolean fieldExistsInJson(String fieldName, JsonNode node) {
        if (node.isObject()) {
            if (node.has(fieldName)) {
                return true;
            }
            for (JsonNode child : node) {
                if (fieldExistsInJson(fieldName, child)) {
                    return true;
                }
            }
        } else if (node.isArray()) {
            for (JsonNode element : node) {
                if (fieldExistsInJson(fieldName, element)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Finds a field name similar to the given fieldName using simple similarity matching.
     */
    private String findSimilarField(String fieldName, JsonNode node) {
        List<String> allFields = getAllFieldNames(node);
        
        // Try exact match first
        for (String field : allFields) {
            if (field.equalsIgnoreCase(fieldName)) {
                return field;
            }
        }
        
        // Try contains match
        for (String field : allFields) {
            if (field.toLowerCase().contains(fieldName.toLowerCase()) || 
                fieldName.toLowerCase().contains(field.toLowerCase())) {
                return field;
            }
        }
        
        return null;
    }

    /**
     * Recursively collects all field names from JSON structure.
     */
    private List<String> getAllFieldNames(JsonNode node) {
        List<String> fields = new ArrayList<>();
        collectFieldNames(node, fields);
        return fields;
    }

    private void collectFieldNames(JsonNode node, List<String> fields) {
        if (node.isObject()) {
            node.fields().forEachRemaining(entry -> {
                fields.add(entry.getKey());
                collectFieldNames(entry.getValue(), fields);
            });
        } else if (node.isArray()) {
            for (JsonNode element : node) {
                collectFieldNames(element, fields);
            }
        }
    }

    /**
     * Result of field path validation.
     */
    public static class ValidationResult {
        private final boolean valid;
        private final List<String> errors;
        private final List<String> warnings;

        public ValidationResult(boolean valid, List<String> errors, List<String> warnings) {
            this.valid = valid;
            this.errors = errors;
            this.warnings = warnings;
        }

        public boolean isValid() {
            return valid;
        }

        public List<String> getErrors() {
            return errors;
        }

        public List<String> getWarnings() {
            return warnings;
        }
    }

    /**
     * Result of single path validation.
     */
    private static class PathValidationResult {
        private final boolean valid;
        private final String error;
        private final String warning;

        public PathValidationResult(boolean valid, String error, String warning) {
            this.valid = valid;
            this.error = error;
            this.warning = warning;
        }

        public boolean isValid() {
            return valid;
        }

        public String getError() {
            return error;
        }

        public boolean isWarning() {
            return warning != null;
        }

        public String getWarning() {
            return warning;
        }
    }
}

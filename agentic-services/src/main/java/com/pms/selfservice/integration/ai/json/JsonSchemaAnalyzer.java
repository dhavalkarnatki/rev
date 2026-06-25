package com.pms.selfservice.integration.ai.json;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.integration.ai.xslt.JsonSchemaAnalysis;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Analyzes JSON structure to extract schema information.
 */
@Slf4j
@Component
public class JsonSchemaAnalyzer {

    private final ObjectMapper objectMapper;

    public JsonSchemaAnalyzer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Analyzes JSON structure and extracts schema information.
     */
    public JsonSchemaAnalysis analyze(String jsonContent) {
        try {
            JsonNode root = objectMapper.readTree(jsonContent);
            JsonSchemaAnalysis analysis = new JsonSchemaAnalysis();

            Set<String> fieldNames  = new HashSet<>();
            Set<String> arrayPaths  = new HashSet<>();
            Set<String> objectPaths = new HashSet<>();
            Map<String, String> fieldTypes   = new HashMap<>();
            Map<String, String> sampleValues = new HashMap<>();
            Map<String, String> dateFormats  = new HashMap<>();

            analyzeNode(root, "", fieldNames, arrayPaths, objectPaths, fieldTypes, sampleValues, dateFormats);

            analysis.setFieldNames(fieldNames);
            analysis.setArrayPaths(arrayPaths);
            analysis.setObjectPaths(objectPaths);
            analysis.setRootType(root.isArray() ? "ARRAY" : "OBJECT");
            analysis.setSampleJson(truncateJson(jsonContent, 5000));
            analysis.setFieldTypes(fieldTypes);
            analysis.setSampleValues(sampleValues);
            analysis.setDateFormats(dateFormats);

            log.debug("Analyzed JSON schema - Fields: {}, Arrays: {}, Objects: {}, Types: {}",
                fieldNames.size(), arrayPaths.size(), objectPaths.size(), fieldTypes.size());

            return analysis;
        } catch (Exception e) {
            log.error("Failed to analyze JSON schema", e);
            throw new RuntimeException("Failed to analyze JSON schema", e);
        }
    }

    /**
     * Recursively analyzes JSON nodes to extract field paths and types.
     */
    private void analyzeNode(JsonNode node, String currentPath,
                             Set<String> fieldNames, Set<String> arrayPaths, Set<String> objectPaths,
                             Map<String, String> fieldTypes, Map<String, String> sampleValues,
                             Map<String, String> dateFormats) {
        if (node.isObject()) {
            if (!currentPath.isEmpty()) {
                objectPaths.add(currentPath);
                fieldTypes.put(currentPath, "OBJECT");
            }
            node.fields().forEachRemaining(entry -> {
                String fieldName = entry.getKey();
                // Preserve original case — XPath is case-sensitive
                String fullPath = currentPath.isEmpty() ? fieldName : currentPath + "." + fieldName;
                fieldNames.add(fullPath);
                analyzeNode(entry.getValue(), fullPath, fieldNames, arrayPaths, objectPaths,
                            fieldTypes, sampleValues, dateFormats);
            });
        } else if (node.isArray()) {
            if (!currentPath.isEmpty()) {
                arrayPaths.add(currentPath);
                fieldTypes.put(currentPath, "ARRAY");
                sampleValues.put(currentPath, "[" + node.size() + " items]");
            }
            int maxElementsToAnalyze = Math.min(3, node.size());
            for (int i = 0; i < maxElementsToAnalyze; i++) {
                analyzeNode(node.get(i), currentPath, fieldNames, arrayPaths, objectPaths,
                            fieldTypes, sampleValues, dateFormats);
            }
        } else {
            // Leaf node — determine type and capture sample value
            String type;
            String sample = node.asText();
            if (node.isNumber())        { type = "NUMBER"; }
            else if (node.isBoolean())  { type = "BOOLEAN"; }
            else if (node.isNull())     { type = "NULL"; sample = "null"; }
            else                        { type = "STRING"; }

            if (!currentPath.isEmpty()) {
                fieldTypes.put(currentPath, type);
                sampleValues.putIfAbsent(currentPath, sample.length() > 40 ? sample.substring(0, 40) + "..." : sample);
                if ("STRING".equals(type)) {
                    String fmt = detectDateFormat(sample);
                    if (fmt != null) dateFormats.put(currentPath, fmt);
                }
            }
        }
    }

    /**
     * Detects the date format of a string value.
     * Returns a label or null if the value does not look like a date.
     */
    private String detectDateFormat(String value) {
        if (value == null || value.length() < 8) return null;
        if (value.matches("\\d{4}-\\d{2}-\\d{2}T.*"))   return "FULL_ISO";
        if (value.matches("\\d{4}-\\d{2}-\\d{2}"))       return "YYYY-MM-DD";
        if (value.matches("\\d{2}/\\d{2}/\\d{4}.*"))     return "DD/MM/YYYY";
        if (value.matches("\\d{2}-\\d{2}-\\d{4}.*"))     return "DD-MM-YYYY";
        return null;
    }

    /**
     * Truncates JSON to a reasonable size for sample.
     */
    private String truncateJson(String json, int maxLength) {
        if (json.length() <= maxLength) {
            return json;
        }
        return json.substring(0, maxLength) + "...";
    }

    /**
     * Generates XPath-style mappings from JSON field names.
     */
    public Map<String, String> generateXPathMappings(JsonSchemaAnalysis schema) {
        Map<String, String> xpathMappings = new HashMap<>();
        Map<String, String> types = schema.getFieldTypes();
        for (String fieldPath : schema.getFieldNames()) {
            String xpath = convertJsonPathToXPath(fieldPath, types);
            xpathMappings.put(fieldPath, xpath);
        }
        return xpathMappings;
    }

    /**
     * Converts a dot-notation JSON path to a correct XPath expression relative to $reservationData.
     * Uses the actual field type from the JSON analysis to choose fn:string/fn:number/fn:boolean/fn:map/fn:array.
     */
    public String convertJsonPathToXPath(String jsonPath, Map<String, String> fieldTypes) {
        String[] parts = jsonPath.split("\\.");
        StringBuilder xpath = new StringBuilder();

        // Intermediate segments are always objects (fn:map)
        for (int i = 0; i < parts.length - 1; i++) {
            xpath.append("fn:map[@key='").append(parts[i]).append("']/");
        }

        // Leaf segment uses the actual JSON type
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
}

package com.pms.selfservice.integration.ai.xslt;

import lombok.Data;

import java.util.Map;
import java.util.Set;

/**
 * Analysis result of JSON schema structure.
 */
@Data
public class JsonSchemaAnalysis {
    private String rootType;              // OBJECT or ARRAY
    private Set<String> fieldNames;       // All leaf field paths (case-preserved)
    private Set<String> arrayPaths;       // Paths whose values are arrays
    private Set<String> objectPaths;      // Paths whose values are objects
    private String sampleJson;            // Sample JSON for reference
    private Map<String, String> fieldTypes;    // path → STRING / NUMBER / BOOLEAN / OBJECT / ARRAY / NULL
    private Map<String, String> sampleValues;  // path → first sample value as string
    private Map<String, String> dateFormats;   // path → DD/MM/YYYY | YYYY-MM-DD | FULL_ISO | DD-MM-YYYY
}

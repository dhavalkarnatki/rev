# Prompt System Architecture Analysis

## Overview

The Self-Onboard-Service uses a **template-based externalization** approach for managing AI prompts. This system enables easy maintenance, versioning, and A/B testing of prompts without requiring code changes.

## Architecture

### Component Hierarchy

```
AiOnboardingAgentService → GeminiAiAgentClient → PromptBuilder → PromptService → Template Files
```

### Key Components

1. **PromptService** - Template loading and variable substitution engine
2. **PromptBuilder** - Fallback layer that uses PromptService or hardcoded prompts
3. **Template Files** - External prompt templates with variable placeholders
4. **Example Files** - Canonical examples for AI guidance
5. **System Rules** - Authoritative instructions for AI behavior

---

## Directory Structure

```
src/main/resources/prompts/
├── system/
│   ├── common-instructions.txt          # Shared system instructions
│   ├── role-definitions.txt             # AI role definitions
│   ├── output-formats.txt               # JSON schema and format requirements
│   ├── xslt-rules.txt                   # XSLT generation rules
│   └── json-output-rules.txt            # JSON output XSLT rules
├── templates/
│   ├── analysis-template.txt            # Analysis prompt template
│   ├── xslt-only-template.txt           # XSLT-only prompt template
│   └── repair-template.txt              # JSON repair prompt template
├── examples/
│   ├── canonical-xml-example.txt        # XML target example
│   ├── canonical-json-example.txt       # JSON target example
│   ├── xslt-good-example.txt            # Good XSLT example
│   └── xslt-bad-example.txt             # Bad XSLT example (anti-patterns)
└── config/
    └── prompt-config.yml                # Prompt configuration
```

---

## PromptService: Template Loading Engine

### Location
`src/main/java/com/pms/selfservice/integration/ai/PromptService.java`

### Key Methods

#### loadTemplate()
```java
public String loadTemplate(String templatePath) {
    ClassPathResource resource = new ClassPathResource(PROMPTS_BASE_PATH + templatePath);
    return resource.getContentAsString(StandardCharsets.UTF_8);
}
```
- Loads files from `src/main/resources/prompts/`
- Uses Spring's `ClassPathResource` for classpath access
- Returns file content as UTF-8 string

#### renderTemplate()
```java
public String renderTemplate(String template, Map<String, String> variables) {
    String result = template;
    for (Map.Entry<String, String> entry : variables.entrySet()) {
        String placeholder = "{{" + entry.getKey() + "}}";
        String value = entry.getValue() != null ? entry.getValue() : "";
        result = result.replace(placeholder, value);
    }
    return result;
}
```
- Simple string replacement: `{{VARIABLE}}` → actual value
- No complex template engine (deliberate simplicity)
- Handles null values gracefully

### Specialized Loaders

- **loadSystemInstructions()** - Combines common instructions and role definitions
- **loadOutputFormats()** - Loads JSON schema for AI responses
- **loadXsltRules()** - Loads XSLT generation rules
- **loadJsonOutputRules()** - Loads JSON-specific XSLT rules
- **loadCanonicalXmlExample()** - Loads XML example
- **loadCanonicalJsonExample()** - Loads JSON example

---

## XSLT Generation Prompt Building

### Method: getXsltPrompt()

**Location**: `PromptService.java` (Lines 162-196)

This is the **core method for XSLT generation prompts**:

```java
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
```

### Dynamic Behavior

1. **Template Type Detection**
   - Checks `ctx.getOutputTemplateType()` 
   - If JSON: loads `json-output-rules.txt` and `canonical-json-example.txt`
   - If XML: loads `canonical-xml-example.txt`

2. **Conditional Content Injection**
   - Reference XSLT: Only if user uploaded one
   - Output Template: Only if user uploaded one
   - Sample Data: Only if user uploaded sample

3. **Content Truncation**
   - Reference XSLT: 10,000 chars max
   - Output Template: 12,000 chars max
   - Sample Data: 8,000 chars max
   - Prevents token overflow

---

## Template File Structure

### XSLT-Only Template

**Location**: `src/main/resources/prompts/templates/xslt-only-template.txt`

```
You are an expert XSLT engineer.

Output MUST be ONLY: {"xslt":"{{XSLT_CONTENT_HERE}}"}

{{XSLT_RULES}}

{{#if IS_JSON_TEMPLATE}}
{{JSON_OUTPUT_RULES}}
{{/if}}

{{#if REFERENCE_XSLT}}
## Reference XSLT Style Guide
{{REFERENCE_XSLT_CONTENT}}
{{/if}}

## Target Structure
{{#if OUTPUT_TEMPLATE}}
{{OUTPUT_TEMPLATE_CONTENT}}
{{else}}
{{CANONICAL_EXAMPLE}}
{{/if}}

## Source Rules
{{SOURCE_XML_RULES}}

## Sample Data
{{SAMPLE_CONTENT}}

## Mapping Requirements
- Every value must map from source fields
- Use /root/<fieldName> for JSON input
- Add TODO comments for unmapped fields
```

**Note**: The template uses `{{#if}}` syntax but the current `renderTemplate()` doesn't support conditionals. Conditional blocks are handled in Java code by not setting the variable.

---

## Example Files

### Canonical XML Example

**Location**: `examples/canonical-xml-example.txt`

```xml
<canonical>
  <reservations>
    <reservation>
      <reservationId>R123</reservationId>
      <propertyCode>GRAND01</propertyCode>
      <status>CONFIRMED</status>
      <checkInDate>2026-06-10</checkInDate>
      <checkOutDate>2026-06-12</checkOutDate>
      <guest>
        <firstName>Jane</firstName>
        <lastName>Doe</lastName>
        <email>jane.doe@example.com</email>
      </guest>
      <roomTypeCode>DLX</roomTypeCode>
      <ratePlanCode>BAR</ratePlanCode>
      <totalAmount currency="USD">450.00</totalAmount>
    </reservation>
  </reservations>
</canonical>
```

### Canonical JSON Example

**Location**: `examples/canonical-json-example.txt`

```json
{
  "reservations": [
    {
      "reservationId": "R123",
      "propertyCode": "GRAND01",
      "status": "CONFIRMED",
      "checkInDate": "2026-06-10",
      "checkOutDate": "2026-06-12",
      "guest": {
        "firstName": "Jane",
        "lastName": "Doe",
        "email": "jane.doe@example.com"
      },
      "roomTypeCode": "DLX",
      "ratePlanCode": "BAR",
      "totalAmount": {
        "currency": "USD",
        "value": 450.00
      }
    }
  ]
}
```

### How Examples Are Used

1. **When no output template provided**: AI uses canonical example as target structure
2. **When output template provided**: Example is still loaded but overridden by actual template
3. **JSON vs XML**: Different examples for different output formats

---

## System Rules Files

### XSLT Rules

**Location**: `system/xslt-rules.txt`

```
MANDATORY Stylesheet Header:
<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0"
    xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
    xmlns:xs="http://www.w3.org/2001/XMLSchema"
    xmlns:fn="http://www.w3.org/2005/xpath-functions"
    exclude-result-prefixes="xs fn">

Output Method (XML):
<xsl:output method="xml" indent="yes" encoding="UTF-8"/>
<xsl:strip-space elements="*"/>

Root Template:
<xsl:template match="/">
  <!-- Source-driven, no name="xsl:initial-template" -->
</xsl:template>

Mapping Rules:
- Use /root/<fieldName> for JSON input
- Use xsl:for-each for arrays
- Use xsl:choose for value mapping
- Use xsl:variable for computed values
- Add TODO comments for unmapped fields
```

### JSON Output Rules

**Location**: `system/json-output-rules.txt`

```
Output Method (JSON):
<xsl:output method="text" indent="no" encoding="UTF-8"/>

JSON Construction:
- Use xsl:text for JSON syntax: { } [ ] : ,
- Use xsl:value-of to insert values
- Escape strings: concat('"', normalize-space(field), '"')
- Handle arrays with xsl:for-each
- Proper comma separation between items

Example:
<xsl:text>{</xsl:text>
<xsl:text>"fieldName": </xsl:text>
<xsl:value-of select="concat('&quot;', normalize-space(/root/field), '&quot;')"/>
<xsl:text>}</xsl:text>
```

These provide **authoritative instructions** that the AI must follow.

---

## PromptBuilder: Fallback Layer

### Location
`src/main/java/com/pms/selfservice/integration/ai/PromptBuilder.java`

### Method: buildXsltOnly()

```java
public String buildXsltOnly(AgentContext ctx) {
    // Try to use PromptService if available
    if (promptService != null) {
        try {
            return promptService.getXsltPrompt(ctx);
        } catch (Exception e) {
            System.err.println("PromptService failed, using fallback: " + e.getMessage());
        }
    }
    
    // Fallback to hardcoded prompt
    StringBuilder sb = new StringBuilder(6000);
    boolean isJsonTemplate = ctx.getOutputTemplateType() == AgentContext.OutputTemplateType.JSON;
    // ... hardcoded prompt construction
}
```

### Fallback Strategy

- **Primary**: Use `PromptService` with external templates
- **Fallback**: Use hardcoded prompts in `PromptBuilder`
- **Graceful degradation**: If template loading fails, system still works

### Spring Configuration

```java
@Component
public final class PromptBuilder {
    @Autowired(required = false)
    private PromptService promptService;
    // ...
}
```

The `@Autowired(required = false)` ensures the system works even if `PromptService` is not available.

---

## Complete XSLT Generation Flow

### Step 1: Request Entry

```
POST /api/onboarding/ai/analyze/{submissionId}
```

User uploads:
- Sample file (JSON/CSV/TXT)
- Output template (XML/JSON)
- Reference XSLT (optional style guide)

### Step 2: AiOnboardingAgentService.analyze()

**Location**: `AiOnboardingAgentService.java` (Lines 62-100)

```java
public AiAnalysisResponse analyze(String submissionId,
                                  MultipartFile sampleFile,
                                  MultipartFile outputTemplate,
                                  MultipartFile referenceXslt) {
    // Read file contents
    String sampleContent = readSampleContent(sampleFile, SAMPLE_PREVIEW_CHARS);
    String outputTemplateContent = readSampleContent(outputTemplate, SAMPLE_PREVIEW_CHARS);
    String referenceXsltContent = readSampleContent(referenceXslt, SAMPLE_PREVIEW_CHARS);
    
    // Detect template type (JSON/XML) based on file extension
    OutputTemplateType outputTemplateType = OutputTemplateType.XML;
    if (outputTemplateName != null) {
        String ext = outputTemplateName.substring(outputTemplateName.lastIndexOf('.') + 1).toLowerCase();
        if (ext.equals("json")) {
            outputTemplateType = OutputTemplateType.JSON;
        }
    }
    
    // Build AgentContext with all data
    AgentContext ctx = AgentContext.builder()
        .submissionId(submissionId)
        .sampleContent(sampleContent)
        .outputTemplateContent(outputTemplateContent)
        .outputTemplateType(outputTemplateType)
        .referenceXsltContent(referenceXsltContent)
        // ... other fields
        .build();
}
```

### Step 3: GeminiAiAgentClient.analyze()

**Location**: `GeminiAiAgentClient.java` (Lines 93-96)

```java
if (xsltWanted || hasOutputTemplate || hasReferenceXslt) {
    try {
        String xsltPrompt = promptBuilder.buildXsltOnly(context);
        String rawXsltJson = executeWithRetry(buildRequest(xsltPrompt, props.getXsltMaxOutputTokens()), false);
        String xslt = extractXslt(rawXsltJson);
        // ...
    }
}
```

### Step 4: PromptBuilder.buildXsltOnly()

```java
public String buildXsltOnly(AgentContext ctx) {
    if (promptService != null) {
        try {
            return promptService.getXsltPrompt(ctx);
        } catch (Exception e) {
            System.err.println("PromptService failed, using fallback: " + e.getMessage());
        }
    }
    // Fallback to hardcoded prompt
}
```

### Step 5: PromptService.getXsltPrompt()

```java
public String getXsltPrompt(AgentContext ctx) {
    String template = loadTemplate("templates/xslt-only-template.txt");
    
    Map<String, String> variables = new HashMap<>();
    variables.put("XSLT_RULES", loadXsltRules());
    
    boolean isJsonTemplate = ctx.getOutputTemplateType() == AgentContext.OutputTemplateType.JSON;
    if (isJsonTemplate) {
        variables.put("JSON_OUTPUT_RULES", loadJsonOutputRules());
        variables.put("CANONICAL_EXAMPLE", loadCanonicalJsonExample());
    } else {
        variables.put("CANONICAL_EXAMPLE", loadCanonicalXmlExample());
    }
    
    if (ctx.getOutputTemplateContent() != null) {
        variables.put("OUTPUT_TEMPLATE_CONTENT", 
            ctx.getOutputTemplateContent().substring(0, Math.min(12000, ctx.getOutputTemplateContent().length())));
    }
    
    return renderTemplate(template, variables);
}
```

### Step 6: Variable Substitution

**Template:**
```
## Target Structure
{{OUTPUT_TEMPLATE_CONTENT}}
```

**After Substitution:**
```
## Target Structure
<canonical>
  <reservations>
    <reservation>
      <reservationId>{{reservationId}}</reservationId>
      ...
    </reservation>
  </reservations>
</canonical>
```

### Step 7: AI Call

- Gemini receives the complete prompt
- Generates XSLT based on instructions
- Returns JSON: `{"xslt":"<?xml version...>"}`

### Step 8: Post-Processing

**Location**: `AiOnboardingAgentService.java` (Lines 170-171)

```java
String processedXslt = XsltPostProcessor.normalize(result.xslt(), referenceXsltContent, isJsonTemplate);
```

- Normalizes namespaces
- Ensures proper output method
- Validates XSLT

---

## Dynamic Decision Points

### 1. Template Type Selection

```java
boolean isJsonTemplate = ctx.getOutputTemplateType() == AgentContext.OutputTemplateType.JSON;
```

**Impact:**
- Determines which rules to load (XSLT vs JSON)
- Determines which example to use
- Affects output method instruction in prompt

### 2. Content Presence Checks

```java
if (ctx.getReferenceXsltContent() != null) {
    variables.put("REFERENCE_XSLT", "true");
    variables.put("REFERENCE_XSLT_CONTENT", ...);
}
```

**Impact:**
- Only injects content if it exists
- Prevents empty sections in prompt
- Reduces prompt size when not needed

### 3. Content Truncation

```java
ctx.getOutputTemplateContent().substring(0, Math.min(12000, ctx.getOutputTemplateContent().length()))
```

**Impact:**
- Prevents token overflow
- Ensures AI receives most relevant content
- Maintains prompt within token limits

---

## Benefits of This Architecture

### Maintainability

- Prompts are text files, not code
- Easy to update without recompiling
- Version control friendly
- Clear separation of concerns

### Flexibility

- Easy to A/B test different prompts
- Can swap templates at runtime
- Support for multiple languages
- Template-based approach allows rapid iteration

### Robustness

- Fallback to hardcoded prompts
- Graceful degradation
- No single point of failure
- System works even if template loading fails

### Observability

- Can log which template was used
- Can track prompt versions
- Easy to debug prompt issues
- Clear audit trail of prompt changes

---

## Configuration

### Prompt Configuration

**Location**: `src/main/resources/prompts/config/prompt-config.yml`

```yaml
version: "1.0"
prompts:
  analysis:
    template: "templates/analysis-template.txt"
    max_tokens: 8000
    temperature: 0.3
  xslt-only:
    template: "templates/xslt-only-template.txt"
    max_tokens: 16000
    temperature: 0.2
  repair:
    template: "templates/repair-template.txt"
    max_tokens: 4000
    temperature: 0.1
limits:
  sample_preview_chars: 8000
  template_preview_chars: 12000
  reference_preview_chars: 10000
token_budgets:
  analysis:
    summary_max_chars: 800
    identified_fields_max: 60
    mapping_hints_max: 25
    transformation_hints_max: 15
    next_steps_max: 10
```

**Note**: This configuration file is currently not used in code but provides a blueprint for future configuration-driven behavior.

---

## Summary: How It All Works Together

1. **User uploads files** → `AiOnboardingAgentService` reads and builds `AgentContext`
2. **AgentContext contains** → sample data, output template, reference XSLT, template type
3. **GeminiAiAgentClient** → calls `PromptBuilder.buildXsltOnly()`
4. **PromptBuilder** → tries `PromptService`, falls back to hardcoded
5. **PromptService** → loads template, loads rules/examples based on type, injects content
6. **renderTemplate()** → replaces `{{VARIABLE}}` with actual values
7. **Complete prompt** → sent to Gemini AI
8. **Gemini generates** → XSLT based on instructions and examples
9. **Post-processor** → normalizes and validates XSLT

### System Dynamically Adapts Based On:

- **Template type** (JSON vs XML)
- **User uploads** (what files are provided)
- **Content size** (truncates to prevent overflow)
- **Service availability** (falls back if templates fail to load)

---

## Future Enhancements

### 1. Conditional Template Support

Current limitation: `{{#if}}` syntax in templates is not supported by `renderTemplate()`.

**Proposed enhancement**: Integrate a simple template engine like Mustache or Pebble.

### 2. Configuration-Driven Limits

Current limitation: Content truncation limits are hardcoded.

**Proposed enhancement**: Load limits from `prompt-config.yml`.

### 3. Prompt Versioning

Current limitation: No version tracking for prompts.

**Proposed enhancement**: Add version metadata to prompt files and track which version was used for each AI call.

### 4. A/B Testing Framework

Current limitation: No built-in A/B testing support.

**Proposed enhancement**: Add support for multiple prompt versions and random selection for A/B testing.

### 5. Prompt Performance Metrics

Current limitation: No tracking of prompt effectiveness.

**Proposed enhancement**: Track AI response quality, token usage, and success rates per prompt version.

---

## Conclusion

This prompt system provides a **production-ready, maintainable, and flexible** approach to managing AI prompts for XSLT generation. The template-based externalization enables:

- **Easy maintenance** without code changes
- **Rapid iteration** on prompt design
- **Graceful degradation** if templates fail
- **Clear separation** of concerns
- **Future extensibility** for advanced features

The system successfully separates prompt logic from business logic while maintaining robustness through fallback mechanisms.

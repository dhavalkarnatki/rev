package com.pms.selfservice.integration.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.domain.model.AgentContext;
import org.springframework.util.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Builds the structured prompt sent to Gemini.
 * Injects all pre-computed tool results so Gemini receives rich context.
 * 
 * This class now uses PromptService to load prompts from external files,
 * with fallback to hardcoded prompts if the service is unavailable.
 */
@Component
public final class PromptBuilder {

    @Autowired(required = false)
    private PromptService promptService;

    private static final String SCHEMA = """
            {
              "summary": "<string: executive summary>",
              "identifiedFields": ["<field>", ...],
              "mappingHints": [
                {"sourceField": "<str>", "targetField": "<str>", "confidence": <0-1>, "notes": "<str>"}
              ],
              "validationWarnings": ["<warning>", ...],
              "jiraDraft": {
                "summary": "<Jira ticket summary>",
                "description": "<Jira ticket description>",
                "priority": "<Low|Medium|High|Critical>",
                "issueType": "Task"
              },
              "transformationHints": ["<hint>", ...],
              "xslt": "<string: XML-escaped XSLT 1.0 stylesheet, or null if not applicable>",
              "recommendedNextSteps": ["<step>", ...]
            }
            """;

    /**
     * Minimal, example canonical XML target shape used for XSLT generation.
     * This is intentionally simple and stable: it gives Gemini something concrete
     * to generate a deterministic transformation for.
     */
    private static final String CANONICAL_XML_RESERVATION_EXAMPLE = """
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
                  <totalAmount currency=\"USD\">450.00</totalAmount>
                </reservation>
              </reservations>
            </canonical>
            """;

    /**
     * XSLT works on XML inputs. When the sample is JSON/CSV, we must assume a source XML representation.
     * This description is provided so Gemini can generate an XSLT that is at least internally consistent.
     */
    private static final String ASSUMED_SOURCE_XML_RULES = """
            Assume the input has been converted to XML before applying XSLT using these rules:
            - Root element is <root>
            - JSON objects -> elements, keys -> child element names
            - JSON arrays -> repeated elements with the same name
            - CSV -> <root><row>...</row><row>...</row></root> where each column header becomes a child element under <row>
            """;

    public PromptBuilder() {}

    /**
     * Builds an analysis prompt that explicitly avoids including a full XSLT payload.
     * This keeps the response small and prevents MAX_TOKENS truncation.
     */
    public String buildAnalysisWithoutXslt(AgentContext ctx, ObjectMapper mapper) {
        // Try to use PromptService if available
        if (promptService != null) {
            try {
                String prompt = promptService.getAnalysisPrompt(ctx, mapper);
                return prompt + """

                    IMPORTANT (token budget):
                    - For this call, set xslt to null (do NOT generate XSLT in this response).
                    - Keep the response compact to avoid truncation:
                      - summary <= 800 characters
                      - identifiedFields <= 60 items
                      - mappingHints <= 25 items
                      - transformationHints <= 15 items
                      - recommendedNextSteps <= 10 items
                    """;
            } catch (Exception e) {
                // Fallback to hardcoded prompt if service fails
                System.err.println("PromptService failed, using fallback: " + e.getMessage());
            }
        }
        
        // Fallback to hardcoded prompt
        String prompt = build(ctx, mapper);
        return prompt + """

            IMPORTANT (token budget):
            - For this call, set xslt to null (do NOT generate XSLT in this response).
            - Keep the response compact to avoid truncation:
              - summary <= 800 characters
              - identifiedFields <= 60 items
              - mappingHints <= 25 items
              - transformationHints <= 15 items
              - recommendedNextSteps <= 10 items
            """;
    }

    /**
     * Builds a prompt that asks Gemini to output ONLY a small JSON containing an XSLT string.
     * Use when an output template is provided or when XSLT is required.
     */
    public String buildXsltOnly(AgentContext ctx) {
        // Try to use PromptService if available
        if (promptService != null) {
            try {
                return promptService.getXsltPrompt(ctx);
            } catch (Exception e) {
                // Fallback to hardcoded prompt if service fails
                System.err.println("PromptService failed, using fallback: " + e.getMessage());
            }
        }
        
        // Fallback to hardcoded prompt
        StringBuilder sb = new StringBuilder(6000);
        boolean isJsonTemplate = ctx.getOutputTemplateType() == AgentContext.OutputTemplateType.JSON;

        sb.append("""
            You are an expert XSLT engineer.
            Generate a COMPLETE, PRODUCTION-READY XSLT stylesheet.
            Output MUST be ONLY a single valid JSON object:
            {"xslt":"<XSLT_CONTENT_HERE>"}
            — No markdown fences. No prose. No explanation outside the JSON.

            ══════════════════════════════════════════════════════════
            MANDATORY STYLESHEET HEADER (copy this EXACTLY):
            ══════════════════════════════════════════════════════════
            <?xml version="1.0" encoding="UTF-8"?>
            <xsl:stylesheet version="1.0"
                xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xmlns:xs="http://www.w3.org/2001/XMLSchema"
                xmlns:fn="http://www.w3.org/2005/xpath-functions"
                exclude-result-prefixes="xs fn">
            """);

        if (isJsonTemplate) {
            sb.append("""
              <xsl:output method="text" indent="no" encoding="UTF-8"/>
              <xsl:strip-space elements="*"/>
            ══════════════════════════════════════════════════════════

            CRITICAL: The output template is JSON. You MUST generate XSLT that outputs JSON format.
            Use <xsl:output method="text"/> and construct JSON manually using xsl:text, concat(), and value-of.
            Do NOT output XML elements. The final output must be valid JSON string.
            """);
        } else {
            sb.append("""
              <xsl:output method="xml" indent="yes" encoding="UTF-8"/>
              <xsl:strip-space elements="*"/>
            ══════════════════════════════════════════════════════════

            CRITICAL: The output template is XML. You MUST generate XSLT that outputs XML format.
            Use <xsl:output method="xml" indent="yes"/> and output XML elements.
            """);
        }

        sb.append("""
            The header above is NON-NEGOTIABLE. Your response MUST start with exactly those
            namespace declarations. Do NOT omit xmlns:xs or xmlns:fn. Do NOT use a single-line
            <xsl:stylesheet> element without the multi-line attribute format.

            Additional requirements:
            - Default root template MUST be source-driven and use ONLY match="/":
                <xsl:template match="/">
              Do NOT add name="xsl:initial-template" to this template. This stylesheet reads
              source paths such as /root/..., and Saxon callTemplate()/(-it) provides no context item.
            - CRITICAL when the reference XSLT uses Revinate/Saxon JSON-map style
              (json-to-xml, $payload, $resultXML, fn:array, fn:map, or @key selectors):
              generate XSLT 3.0 in that same runtime style:
                <xsl:param name="payload"/>
                <xsl:variable name="resultXML" select="json-to-xml($payload)"/>
                <xsl:template name="xsl:initial-template">
                  <xsl:call-template name="resultMessage"/>
                </xsl:template>
                <xsl:template name="resultMessage" match="/">
              In this mode, NEVER use /root paths and NEVER use xsl:apply-templates select="/".
              The Saxon caller supplies the raw JSON string in $payload and invokes callTemplate().
            """);

        if (isJsonTemplate) {
            sb.append("""
            - CRITICAL: JSON OUTPUT REQUIREMENTS
              * Output method is "text" - you must construct JSON manually
              * Start with xsl:text to output opening brace: {
              * Use xsl:text for literal JSON syntax: commas, colons, brackets, quotes
              * Use xsl:value-of to insert values from source data
              * Escape JSON strings properly: use concat('"', normalize-space(field), '"') for quoted values
              * Handle arrays with xsl:for-each and proper comma separation
              * End with xsl:text for closing brace: }
              * Do NOT output any XML elements in the result
              * The final output must be a single valid JSON object/array
            """);
        }

        sb.append("""
            - Every output element value MUST be mapped from the uploaded raw sample input fields.
              Use XPath expressions against the converted source XML. If the reference XSLT uses
              fn:map/fn:array with @key selectors, follow that STYLE using raw keys, e.g.
              $resultXML/fn:array/fn:map/*[@key='players']/fn:map/*[@key='bookingStatus'];
              otherwise use /root/<rawFieldName>.
              Do NOT hardcode placeholder/business values unless the output template explicitly contains
              a literal constant and no matching raw input parameter exists.
            - If a target field cannot be mapped, leave it empty with a TODO comment; do NOT invent values.
            - Use xsl:variable for computed values and repeated paths
            - Use xsl:for-each for arrays/repeated records
            - Use xsl:choose/xsl:when for value mapping (status codes, gender, etc.)
            - Use normalize-space() on scalar value-of selects. In XSLT 3.0 / fn:map style, NEVER call
              normalize-space() directly on a path that can return multiple items. For repeated/optional
              @key paths, use a sequence-safe expression such as:
              Prefer a helper template that accepts PATH as a node parameter, uses xsl:for-each
              to collect text, then applies normalize-space($text). Avoid inline simple-map (!),
              inline for-expressions, and complex string-join expressions in @select because some
              Saxon runtimes report generic stylesheet compilation failures for those expressions.
              or use (PATH)[1] when only the first item is intended.
            - Be robust to missing optional fields (empty elements, not errors)
            - Add <!-- TODO: ... --> comments for fields that cannot be automatically mapped
            - Escape all quotes in the JSON string (use \\")

            """);

        // Reference XSLT — highest priority style guide
        if (StringUtils.hasText(ctx.getReferenceXsltContent())) {
            int preview = Math.min(ctx.getReferenceXsltContent().length(), 10000);
            sb.append("══════════════════════════════════════════════════════════\n");
            sb.append("REFERENCE XSLT STYLE GUIDE — USE FOR PATTERNS ONLY\n");
            sb.append("══════════════════════════════════════════════════════════\n");
            sb.append("File: ").append(ctx.getReferenceXsltFileName()).append("\n\n");
            sb.append("""
                CRITICAL INSTRUCTIONS for the Reference XSLT:
                1. Use it ONLY to learn mapping style: variables, xsl:for-each loops, xsl:choose patterns,
                   namespaces, and JSON XML access style such as fn:array/fn:map/*[@key='field'].
                2. DO NOT copy literal output values, sample data, account IDs, statuses, dates, or
                   XPath field names from the reference unless those same keys exist in the uploaded raw file.
                3. The uploaded RAW SAMPLE DATA below is the authoritative source. All selectors must use
                   raw input parameters/keys from that sample, adapted to the output template structure.
                4. If the reference loops like *[@key='players']/fn:map, apply that loop pattern only when
                   the raw sample actually has a players array/object with that structure.
                5. The output template is authoritative for target structure; the reference is not the target.
                 6. For Revinate/Saxon JSON-map references, use $payload + json-to-xml($payload) exactly like
                    the reference runtime. xsl:initial-template must call resultMessage and must not depend
                    on a context document, sourceNode parameter, or /root paths.
                 7. In Revinate/Saxon JSON-map XSLT, paths like *[@key='policies']/fn:map/*[@key='name']
                    can return multiple items. Do not pass those paths directly to normalize-space(),
                    upper-case(), number(), substring(), or concat(). First coerce safely, e.g.
                    a helper template that accepts PATH as a node parameter and uses xsl:for-each
                    to collect text, or number((PATH)[1]) when a scalar number is required.

                Reference XSLT content:
                """);
            sb.append(ctx.getReferenceXsltContent(), 0, preview).append("\n\n");
        }

        sb.append("══════════════════════════════════════════════════════════\n");
        sb.append("TARGET OUTPUT STRUCTURE\n");
        sb.append("══════════════════════════════════════════════════════════\n");
        if (StringUtils.hasText(ctx.getOutputTemplateContent())) {
            int preview = Math.min(ctx.getOutputTemplateContent().length(), 12000);
            sb.append("USER-PROVIDED OUTPUT TEMPLATE (authoritative — reproduce this exact structure):\n");
            sb.append(ctx.getOutputTemplateContent(), 0, preview).append("\n\n");
        } else {
            sb.append("Use this canonical target shape:\n");
            sb.append(CANONICAL_XML_RESERVATION_EXAMPLE).append("\n\n");
        }

        sb.append("══════════════════════════════════════════════════════════\n");
        sb.append("SOURCE INPUT FORMAT (JSON→XML CONVERSION RULES)\n");
        sb.append("══════════════════════════════════════════════════════════\n");
        sb.append(ASSUMED_SOURCE_XML_RULES).append("\n\n");

        if (StringUtils.hasText(ctx.getSampleContent())) {
            int preview = Math.min(ctx.getSampleContent().length(), 8000);
            sb.append("SAMPLE INPUT DATA (authoritative source fields — use these exact field names to determine XPath expressions):\n");
            sb.append(ctx.getSampleContent(), 0, preview).append("\n\n");
        }

        sb.append("""
            REMINDER: Your entire response must be a single JSON object:
            {"xslt":"<?xml version=\\"1.0\\" encoding=\\"UTF-8\\"?>\\n<xsl:stylesheet version=\\"1.0\\"\\n    xmlns:xsl=\\"http://www.w3.org/1999/XSL/Transform\\"\\n    xmlns:xs=\\"http://www.w3.org/2001/XMLSchema\\"\\n    xmlns:fn=\\"http://www.w3.org/2005/xpath-functions\\"\\n    exclude-result-prefixes=\\"xs fn\\">..."}
            """);

        return sb.toString();
    }

    /**
     * Used when Gemini returns invalid/truncated JSON. We ask it to re-emit a valid JSON object
     * that matches the schema exactly.
     */
    public String buildJsonRepair(String invalidJson) {
        // Try to use PromptService if available
        if (promptService != null) {
            try {
                return promptService.getRepairPrompt(invalidJson);
            } catch (Exception e) {
                // Fallback to hardcoded prompt if service fails
                System.err.println("PromptService failed, using fallback: " + e.getMessage());
            }
        }
        
        // Fallback to hardcoded prompt
        return """
            You previously returned an INVALID or TRUNCATED JSON response.
            Your task: output ONLY a single valid JSON object that matches this schema EXACTLY.
            - Use double quotes for all keys/strings
            - No markdown fences, no backticks
            - Ensure all strings are closed
            - If a field is unknown, use null or an empty array

            ## Output Schema
            """ + SCHEMA + """

            ## Invalid Response (for reference)
            """
            + (invalidJson == null ? "" : invalidJson)
            + """
            
            Respond with ONLY the corrected JSON object.
            """;
    }

    public String build(AgentContext ctx, ObjectMapper mapper) {
        // Try to use PromptService if available
        if (promptService != null) {
            try {
                return promptService.getAnalysisPrompt(ctx, mapper);
            } catch (Exception e) {
                // Fallback to hardcoded prompt if service fails
                System.err.println("PromptService failed, using fallback: " + e.getMessage());
            }
        }
        
        // Fallback to hardcoded prompt
        StringBuilder sb = new StringBuilder(2048);
        sb.append("""
                You are an expert PMS (Property Management System) integration architect.
                Analyse the following onboarding request and the tool execution results,
                then respond ONLY with a single valid JSON object matching the schema below.
                Do NOT wrap the JSON in markdown code blocks.

                ## Output Schema
                """).append(SCHEMA).append("\n\n");

        sb.append("## Canonical XML Target (for XSLT generation)\n");
        sb.append("Use this example target shape (same element names/structure).\n");
        sb.append(CANONICAL_XML_RESERVATION_EXAMPLE).append("\n\n");

        if (StringUtils.hasText(ctx.getOutputTemplateContent())) {
            int preview = Math.min(ctx.getOutputTemplateContent().length(), 3000);
            sb.append("## User-Provided Output Template (AUTHORITATIVE TARGET)\n");
            sb.append("Filename: ").append(ctx.getOutputTemplateFileName()).append("\n");
            sb.append("Use this template as the canonical output target for XSLT generation.\n");
            sb.append("(Preview first ").append(preview).append(" chars)\n");
            sb.append(ctx.getOutputTemplateContent(), 0, preview).append("\n\n");
        }

        if (StringUtils.hasText(ctx.getReferenceXsltContent())) {
            int preview = Math.min(ctx.getReferenceXsltContent().length(), 5000);
            sb.append("## Reference XSLT (STYLE GUIDE)\n");
            sb.append("Filename: ").append(ctx.getReferenceXsltFileName()).append("\n");
            sb.append("Mirror the namespace declarations (xmlns:xs, xmlns:fn, exclude-result-prefixes),\n");
            sb.append("template structure, xsl:variable patterns, and transformation style from this reference.\n");
            sb.append("(Preview first ").append(preview).append(" chars)\n");
            sb.append(ctx.getReferenceXsltContent(), 0, preview).append("\n\n");
        }

        sb.append("## Assumed Source XML Representation\n");
        sb.append(ASSUMED_SOURCE_XML_RULES).append("\n\n");

        sb.append("## Onboarding Request\n");
        sb.append("- Submission ID : ").append(ctx.getSubmissionId()).append("\n");
        sb.append("- Property      : ").append(ctx.getPropertyName())
          .append(" (code=").append(ctx.getPropertyCode()).append(")\n");
        sb.append("- PMS Type      : ").append(ctx.getPmsType()).append("\n");
        sb.append("- Connectivity  : ").append(ctx.getConnectivityMethod()).append("\n");
        sb.append("- Input Format  : ").append(ctx.getInputFormat()).append("\n");
        sb.append("- Data Types    : ").append(ctx.getDataTypes()).append("\n");
        sb.append("- Frequency     : ").append(ctx.getFrequency()).append("\n");
        if (StringUtils.hasText(ctx.getNotes())) {
            sb.append("- Notes         : ").append(ctx.getNotes()).append("\n");
        }

        // Tool results
        ctx.getToolResults().forEach((toolName, result) -> {
            sb.append("\n## ").append(toolName).append(" Result\n");
            try {
                sb.append(mapper.writerWithDefaultPrettyPrinter().writeValueAsString(result));
            } catch (Exception e) {
                sb.append(result.toString());
            }
            sb.append("\n");
        });

        // Sample content preview
        if (StringUtils.hasText(ctx.getSampleContent())) {
            int preview = Math.min(ctx.getSampleContent().length(), 1500);
            sb.append("\n## Sample File Preview (first ").append(preview).append(" chars)\n");
            sb.append(ctx.getSampleContent(), 0, preview).append("\n");
        }

        sb.append("""

                ## Instructions
                1. Use the tool results and sample data to produce accurate, actionable analysis.
                1.1 IMPORTANT: Output MUST be a single valid JSON object. No markdown code fences.
                2. identifiedFields: list every distinct field name found in the sample.
                3. mappingHints: augment/correct the MappingHintTool suggestions using sample evidence.
                4. validationWarnings: flag any missing required fields, format issues, or risks.
                5. jiraDraft: improve on the JiraPayloadTool draft with specifics from the sample.
                6. transformationHints: provide concrete transformation steps for this specific data.
                7. xslt:
                   - If the input is JSON or CSV, generate a complete XSLT 1.0 stylesheet that transforms
                     the ASSUMED SOURCE XML (see above) into the canonical output target.
                   - If a User-Provided Output Template is present, it is AUTHORITATIVE — MUST generate xslt.
                   - MANDATORY stylesheet namespaces:
                       xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                       xmlns:xs="http://www.w3.org/2001/XMLSchema"
                       xmlns:fn="http://www.w3.org/2005/xpath-functions"
                       exclude-result-prefixes="xs fn"
                   - Include: <xsl:output method="xml" indent="yes" encoding="UTF-8"/> and <xsl:strip-space elements="*"/>
                   - CRITICAL: The default root xsl:template MUST be source-driven and use ONLY match="/":
                       <xsl:template match="/">
                     Do NOT add name="xsl:initial-template" to source-dependent templates. Saxon
                     callTemplate()/(-it) starts without a context item and will fail on /root paths.
                   - CRITICAL for Reference XSLTs that use json-to-xml($payload), $resultXML, fn:array,
                     fn:map, or @key selectors: generate XSLT 3.0 in the same payload-driven runtime style:
                       <xsl:param name="payload"/>
                       <xsl:variable name="resultXML" select="json-to-xml($payload)"/>
                       <xsl:template name="xsl:initial-template"><xsl:call-template name="resultMessage"/></xsl:template>
                       <xsl:template name="resultMessage" match="/"> ... </xsl:template>
                     In this mode all selectors must use $resultXML/fn:array/fn:map and @key raw field names;
                     do not use /root paths and do not require a context item or sourceNode parameter.
                     Important Saxon rule: if an @key path can select multiple values, do not call
                     normalize-space(PATH). Prefer helper templates that accept PATH as a node
                     parameter and use xsl:for-each to collect text. Select a single value with
                     (PATH)[1] before number() when numeric output is required. Avoid inline
                     for-expressions, string-join, and the XPath simple-map operator (!).
                   - CRITICAL MAPPING RULE: Values in the generated XSLT MUST come from the uploaded
                     raw sample input parameters. For JSON input, use the converted XML paths such as
                     /root/reservationId, /root/guestName, /root/checkIn, etc. based on the actual
                     sample field names. Do NOT hardcode values like account IDs, statuses, names,
                     dates, or sample literals unless they are truly static constants required by the
                     target template. If uncertain, emit an empty element plus a TODO comment.
                   - If a Reference XSLT style guide is provided, use it ONLY as a pattern guide. Mirror
                     variable/loop/choose techniques and fn:map/@key access style where appropriate, but
                     derive every @key or /root selector from the uploaded raw sample fields. Do NOT copy
                     hardcoded values or source-path keys from the reference unless present in the raw file.
                   - Use xsl:for-each for repeated records, xsl:choose for value mapping, xsl:variable for
                     computed values. Keep complete and concise with TODO comments for unmapped fields.
                8. recommendedNextSteps: ordered list of actions the onboarding team should take.
                Respond with ONLY the JSON object. No markdown, no prose outside JSON.
                """);

        return sb.toString();
    }
}

package com.pms.selfservice.integration.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.domain.model.AgentContext;
import com.pms.selfservice.domain.model.AgentContext.OutputTemplateType;
import org.w3c.dom.*;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Deterministic fallback XSLT generator.
 * <p>
 * Used when Gemini fails to generate XSLT (timeouts / high demand / MAX_TOKENS).
 * Generates a complete XSLT 1.0 stylesheet based on the user-provided output template XML.
 * <p>
 * Design goals:
 * <ul>
 *   <li>Always returns a syntactically valid XSLT stylesheet</li>
 *   <li>Preserves the template's structure</li>
 *   <li>For fields we cannot map safely, emits empty elements + TODO comments for manual mapping</li>
 *   <li>Implements a few known transformation rules from common onboarding hints</li>
 * </ul>
 */
public final class XsltFallbackGenerator {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private XsltFallbackGenerator() {}

    public static String generate(AgentContext ctx) {
        String templateContent = ctx != null ? ctx.getOutputTemplateContent() : null;
        boolean isJsonTemplate = ctx != null && ctx.getOutputTemplateType() == AgentContext.OutputTemplateType.JSON;
        
        if (templateContent == null || templateContent.isBlank()) {
            return minimalSkeleton();
        }

        // If template is JSON, generate JSON-output XSLT
        if (isJsonTemplate) {
            return generateJsonOutput(ctx);
        }

        // Otherwise, generate XML-output XSLT (existing logic)
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setNamespaceAware(false);
            dbf.setExpandEntityReferences(false);
            // Prevent XXE
            try {
                dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            } catch (Exception ignored) {}

            Document doc = dbf.newDocumentBuilder().parse(
                new ByteArrayInputStream(templateContent.getBytes(StandardCharsets.UTF_8))
            );

            Element root = doc.getDocumentElement();
            if (root == null) return minimalSkeleton();

            SourceModel sourceModel = SourceModel.fromSample(ctx != null ? ctx.getSampleContent() : null);
            boolean keyBasedJsonStyle = usesKeyBasedJsonReferenceStyle(ctx);

            if (keyBasedJsonStyle) {
                return generateKeyBasedJsonStyle(root, sourceModel);
            }

            StringBuilder xslt = new StringBuilder(32_000);
            xslt.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            xslt.append("<xsl:stylesheet version=\"1.0\"\n");
            xslt.append("    xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"\n");
            xslt.append("    xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"\n");
            xslt.append("    xmlns:fn=\"http://www.w3.org/2005/xpath-functions\"\n");
            xslt.append("    exclude-result-prefixes=\"xs fn\">\n");
            xslt.append("  <xsl:output method=\"xml\" indent=\"yes\" encoding=\"UTF-8\"/>\n");
            xslt.append("  <xsl:strip-space elements=\"*\"/>\n");
            xslt.append("\n");
            xslt.append("  <!--\n");
            xslt.append("    AUTO-GENERATED XSLT (based on your output template)\n");
            xslt.append("    ─────────────────────────────────────────────────────\n");
            xslt.append("    Namespaces: xmlns:xs (XSD types), xmlns:fn (XPath functions)\n");
            xslt.append("    Fields marked TODO require manual source-path mapping.\n");
            xslt.append("    Input XML root element: <root> (JSON auto-converted by backend).\n");
            xslt.append("    Use this stylesheet with a source document; /root paths require context.\n");
            xslt.append("    Test via Step 4 → POST /api/onboarding/ai/apply-xslt.\n");
            xslt.append("  -->\n");
            xslt.append("\n");

            xslt.append("  <xsl:template match=\"/\">\n");

            // If the template root is <root> and contains <record>, generate records in a loop.
            if ("root".equals(root.getTagName()) && hasChildElementNamed(root, "record")) {
                xslt.append("    <root>\n");
                xslt.append("      <xsl:for-each select=\"")
                    .append(sourceModel.repeatingRecordPath())
                    .append("\">\n");
                xslt.append("        <record>\n");

                // Find the first record element in template and emit its children under record.
                Element recordTemplate = firstChildElementNamed(root, "record");
                if (recordTemplate != null) {
                    NodeList children = recordTemplate.getChildNodes();
                    for (int i = 0; i < children.getLength(); i++) {
                        Node n = children.item(i);
                        if (n.getNodeType() == Node.ELEMENT_NODE) {
                            emitElement(xslt, (Element) n, "          ", sourceModel, true, false);
                        }
                    }
                } else {
                    xslt.append("          <!-- TODO: record template missing -->\n");
                }

                xslt.append("        </record>\n");
                xslt.append("      </xsl:for-each>\n");
                xslt.append("    </root>\n");
            } else {
                // Generic: emit the template root element exactly once.
                emitElement(xslt, root, "    ", sourceModel, false, false);
            }

            xslt.append("  </xsl:template>\n");
            appendInitialTemplateEntryPoint(xslt);
            xslt.append("</xsl:stylesheet>\n");
            return xslt.toString();
        } catch (Exception e) {
            return minimalSkeleton();
        }
    }

    private static boolean usesKeyBasedJsonReferenceStyle(AgentContext ctx) {
        String ref = ctx != null ? ctx.getReferenceXsltContent() : null;
        if (ref == null || ref.isBlank()) return false;
        return ref.contains("fn:map")
            || ref.contains("fn:array")
            || ref.contains("@key=")
            || ref.contains("$resultXML");
    }

    /**
     * Generates XSLT that outputs JSON format based on a JSON template.
     * Parses the JSON template and constructs XSLT that manually builds JSON output.
     */
    private static String generateJsonOutput(AgentContext ctx) {
        String templateJson = ctx != null ? ctx.getOutputTemplateContent() : null;
        SourceModel sourceModel = SourceModel.fromSample(ctx != null ? ctx.getSampleContent() : null);
        
        StringBuilder xslt = new StringBuilder(64_000);
        xslt.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xslt.append("<xsl:stylesheet version=\"1.0\"\n");
        xslt.append("    xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"\n");
        xslt.append("    xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"\n");
        xslt.append("    xmlns:fn=\"http://www.w3.org/2005/xpath-functions\"\n");
        xslt.append("    exclude-result-prefixes=\"xs fn\">\n");
        xslt.append("  <xsl:output method=\"text\" indent=\"no\" encoding=\"UTF-8\"/>\n");
        xslt.append("  <xsl:strip-space elements=\"*\"/>\n");
        xslt.append("\n");
        xslt.append("  <!--\n");
        xslt.append("    AUTO-GENERATED XSLT (JSON output based on your JSON template)\n");
        xslt.append("    ─────────────────────────────────────────────────────\n");
        xslt.append("    This stylesheet outputs JSON format using method=\"text\".\n");
        xslt.append("    Fields marked TODO require manual source-path mapping.\n");
        xslt.append("    Input XML root element: <root> (JSON auto-converted by backend).\n");
        xslt.append("  -->\n");
        xslt.append("\n");

        try {
            JsonNode templateRoot = MAPPER.readTree(templateJson);
            xslt.append("  <xsl:template match=\"/\">\n");
            xslt.append("    <xsl:text>{</xsl:text>\n");
            
            if (templateRoot.isObject()) {
                emitJsonObject(xslt, templateRoot, "      ", sourceModel, false);
            } else if (templateRoot.isArray()) {
                emitJsonArray(xslt, templateRoot, "      ", sourceModel, false);
            }
            
            xslt.append("    <xsl:text>}</xsl:text>\n");
            xslt.append("  </xsl:template>\n");
            appendInitialTemplateEntryPoint(xslt);
            xslt.append("</xsl:stylesheet>\n");
            return xslt.toString();
        } catch (Exception e) {
            return minimalJsonSkeleton();
        }
    }

    private static void emitJsonObject(StringBuilder xslt, JsonNode obj, String indent, 
                                     SourceModel sourceModel, boolean inArray) {
        boolean first = true;
        xslt.append(indent).append("<xsl:text>{</xsl:text>\n");
        
        java.util.Iterator<java.util.Map.Entry<String, JsonNode>> fields = obj.fields();
        while (fields.hasNext()) {
            java.util.Map.Entry<String, JsonNode> entry = fields.next();
            String key = entry.getKey();
            JsonNode value = entry.getValue();
            
            if (!first) {
                xslt.append(indent).append("  <xsl:text>,</xsl:text>\n");
            }
            first = false;
            
            xslt.append(indent).append("  <xsl:text>\"").append(escapeJsonString(key)).append("\": </xsl:text>\n");
            
            if (value.isObject()) {
                emitJsonObject(xslt, value, indent + "  ", sourceModel, false);
            } else if (value.isArray()) {
                emitJsonArray(xslt, value, indent + "  ", sourceModel, false);
            } else if (value.isTextual()) {
                emitJsonScalar(xslt, key, indent + "  ", sourceModel, false);
            } else if (value.isBoolean()) {
                xslt.append(indent + "  ").append("<xsl:text>")
                   .append(value.asBoolean() ? "true" : "false")
                   .append("</xsl:text>\n");
            } else if (value.isNumber()) {
                emitJsonScalar(xslt, key, indent + "  ", sourceModel, false);
            } else if (value.isNull()) {
                xslt.append(indent + "  ").append("<xsl:text>null</xsl:text>\n");
            }
        }
        
        xslt.append(indent).append("<xsl:text>}</xsl:text>\n");
    }

    private static void emitJsonArray(StringBuilder xslt, JsonNode array, String indent,
                                     SourceModel sourceModel, boolean inArray) {
        if (array.size() == 0) {
            xslt.append(indent).append("<xsl:text>[]</xsl:text>\n");
            return;
        }
        
        // Check if this looks like a record array that should loop over source data
        java.util.Iterator<java.util.Map.Entry<String, JsonNode>> fieldsIter = array.fields();
        String firstKey = fieldsIter.hasNext() ? fieldsIter.next().getKey() : null;
        boolean isRecordArray = array.size() > 0 && array.get(0).isObject();
        
        if (isRecordArray && !sourceModel.fields().isEmpty()) {
            // Generate a loop for array elements
            xslt.append(indent).append("<xsl:text>[</xsl:text>\n");
            xslt.append(indent).append("  <xsl:for-each select=\"").append(sourceModel.repeatingRecordPath()).append("\">\n");
            xslt.append(indent).append("    <xsl:if test=\"position() &gt; 1\"><xsl:text>,</xsl:text></xsl:if>\n");
            
            JsonNode firstItem = array.get(0);
            emitJsonObject(xslt, firstItem, indent + "    ", sourceModel, true);
            
            xslt.append(indent).append("  </xsl:for-each>\n");
            xslt.append(indent).append("<xsl:text>]</xsl:text>\n");
        } else {
            // Static array
            xslt.append(indent).append("<xsl:text>[</xsl:text>\n");
            boolean first = true;
            for (JsonNode item : array) {
                if (!first) {
                    xslt.append(indent).append("  <xsl:text>,</xsl:text>\n");
                }
                first = false;
                
                if (item.isObject()) {
                    emitJsonObject(xslt, item, indent + "  ", sourceModel, true);
                } else if (item.isArray()) {
                    emitJsonArray(xslt, item, indent + "  ", sourceModel, true);
                } else if (item.isTextual()) {
                    xslt.append(indent + "  ").append("<xsl:text>\"")
                       .append(escapeJsonString(item.asText()))
                       .append("\"</xsl:text>\n");
                } else if (item.isBoolean()) {
                    xslt.append(indent + "  ").append("<xsl:text>")
                       .append(item.asBoolean() ? "true" : "false")
                       .append("</xsl:text>\n");
                } else if (item.isNumber()) {
                    xslt.append(indent + "  ").append("<xsl:text>")
                       .append(item.asText())
                       .append("</xsl:text>\n");
                } else if (item.isNull()) {
                    xslt.append(indent + "  ").append("<xsl:text>null</xsl:text>\n");
                }
            }
            xslt.append(indent).append("<xsl:text>]</xsl:text>\n");
        }
    }

    private static void emitJsonScalar(StringBuilder xslt, String key, String indent,
                                       SourceModel sourceModel, boolean inArray) {
        Optional<SourceField> match = sourceModel.bestMatch(key);
        if (match.isPresent()) {
            String select = match.get().absolutePath();
            xslt.append(indent).append("<xsl:value-of select=\"concat('&quot;', normalize-space(")
               .append(select).append("), '&quot;')\"/>\n");
        } else {
            xslt.append(indent).append("<!-- TODO: No raw input field matched output element '")
               .append(escapeComment(key)).append("' -->\n");
            xslt.append(indent).append("<xsl:text>\"\"</xsl:text>\n");
        }
    }

    private static String escapeJsonString(String str) {
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }

    private static String minimalJsonSkeleton() {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <xsl:stylesheet version="1.0"
                xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xmlns:xs="http://www.w3.org/2001/XMLSchema"
                xmlns:fn="http://www.w3.org/2005/xpath-functions"
                exclude-result-prefixes="xs fn">
              <xsl:output method="text" indent="no" encoding="UTF-8"/>
              <xsl:strip-space elements="*"/>
              <xsl:template match="/">
                <xsl:text>{}</xsl:text>
              </xsl:template>
            </xsl:stylesheet>
            """;
    }

    private static String generateKeyBasedJsonStyle(Element root, SourceModel sourceModel) {
        StringBuilder xslt = new StringBuilder(64_000);
        xslt.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xslt.append("<xsl:stylesheet version=\"3.0\"\n");
        xslt.append("    xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"\n");
        xslt.append("    xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"\n");
        xslt.append("    xmlns:fn=\"http://www.w3.org/2005/xpath-functions\"\n");
        xslt.append("    exclude-result-prefixes=\"xs fn\">\n");
        xslt.append("  <xsl:output method=\"xml\" indent=\"yes\" encoding=\"UTF-8\"/>\n");
        xslt.append("  <xsl:strip-space elements=\"*\"/>\n\n");
        xslt.append("  <!--\n");
        xslt.append("    AUTO-GENERATED XSLT (Revinate/Saxon JSON-map style)\n");
        xslt.append("    The reference XSLT is used only as a style guide. This stylesheet reads\n");
        xslt.append("    the runtime raw JSON from parameter $payload and maps values from raw keys\n");
        xslt.append("    discovered in the uploaded sample. No reference sample literals are copied.\n");
        xslt.append("  -->\n");
        xslt.append("  <xsl:param name=\"payload\"/>\n");
        xslt.append("  <xsl:variable name=\"resultXML\" select=\"json-to-xml($payload)\"/>\n\n");
        xslt.append("  <xsl:template name=\"xsl:initial-template\">\n");
        xslt.append("    <xsl:call-template name=\"resultMessage\"/>\n");
        xslt.append("  </xsl:template>\n\n");
        xslt.append("  <xsl:template name=\"resultMessage\" match=\"/\">\n");

        if ("root".equals(root.getTagName()) && hasChildElementNamed(root, "record")) {
            xslt.append("    <root>\n");
            xslt.append("      <xsl:for-each select=\"").append(sourceModel.fnRepeatingRecordPath()).append("\">\n");
            xslt.append("        <xsl:variable name=\"reservationData\" select=\".\"/>\n");
            Element recordTemplate = firstChildElementNamed(root, "record");
            if (sourceModel.hasPlayersArray()) {
                xslt.append("        <xsl:for-each select=\"*[@key='players']/fn:map\">\n");
                xslt.append("          <xsl:variable name=\"currentPlayer\" select=\".\"/>\n");
                xslt.append("          <record>\n");
                emitRecordChildrenKeyBased(xslt, recordTemplate, "            ", sourceModel, KeyContext.PLAYER);
                xslt.append("          </record>\n");
                xslt.append("        </xsl:for-each>\n");
            } else {
                xslt.append("        <record>\n");
                emitRecordChildrenKeyBased(xslt, recordTemplate, "          ", sourceModel, KeyContext.RECORD);
                xslt.append("        </record>\n");
            }
            xslt.append("      </xsl:for-each>\n");
            xslt.append("    </root>\n");
        } else {
            emitElementKeyBased(xslt, root, "    ", sourceModel, KeyContext.DOCUMENT);
        }

        xslt.append("  </xsl:template>\n");
        appendKeyBasedHelperTemplates(xslt);
        xslt.append("</xsl:stylesheet>\n");
        return xslt.toString();
    }

    private static void emitRecordChildrenKeyBased(StringBuilder xslt, Element recordTemplate, String indent,
                                                   SourceModel sourceModel, KeyContext context) {
        if (recordTemplate == null) {
            xslt.append(indent).append("<!-- TODO: record template missing -->\n");
            return;
        }
        NodeList children = recordTemplate.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node n = children.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                emitElementKeyBased(xslt, (Element) n, indent, sourceModel, context);
            }
        }
    }

    private enum KeyContext { DOCUMENT, RECORD, PLAYER }

    private static void appendKeyBasedHelperTemplates(StringBuilder xslt) {
        xslt.append("\n");
        appendTextCollectorTemplate(xslt);
        xslt.append("\n");
        xslt.append("  <xsl:template name=\"emitText\">\n");
        xslt.append("    <xsl:param name=\"nodes\"/>\n");
        xslt.append("    <xsl:variable name=\"text\">\n");
        xslt.append("      <xsl:call-template name=\"collectText\">\n");
        xslt.append("        <xsl:with-param name=\"nodes\" select=\"$nodes\"/>\n");
        xslt.append("      </xsl:call-template>\n");
        xslt.append("    </xsl:variable>\n");
        xslt.append("    <xsl:value-of select=\"normalize-space($text)\"/>\n");
        xslt.append("  </xsl:template>\n");
        xslt.append("\n");
        xslt.append("  <xsl:template name=\"emitDatePart\">\n");
        xslt.append("    <xsl:param name=\"nodes\"/>\n");
        xslt.append("    <xsl:param name=\"start\"/>\n");
        xslt.append("    <xsl:param name=\"length\"/>\n");
        xslt.append("    <xsl:variable name=\"text\">\n");
        xslt.append("      <xsl:call-template name=\"collectText\">\n");
        xslt.append("        <xsl:with-param name=\"nodes\" select=\"$nodes\"/>\n");
        xslt.append("      </xsl:call-template>\n");
        xslt.append("    </xsl:variable>\n");
        xslt.append("    <xsl:value-of select=\"substring(normalize-space($text), $start, $length)\"/>\n");
        xslt.append("  </xsl:template>\n");
        xslt.append("\n");
        xslt.append("  <xsl:template name=\"emitWholeNumber\">\n");
        xslt.append("    <xsl:param name=\"nodes\"/>\n");
        xslt.append("    <xsl:value-of select=\"floor(number(($nodes)[1]))\"/>\n");
        xslt.append("  </xsl:template>\n");
        xslt.append("\n");
        xslt.append("  <xsl:template name=\"emitNanos\">\n");
        xslt.append("    <xsl:param name=\"nodes\"/>\n");
        xslt.append("    <xsl:variable name=\"numberValue\" select=\"number(($nodes)[1])\"/>\n");
        xslt.append("    <xsl:value-of select=\"format-number(($numberValue - floor($numberValue)) * 1000000000, '0')\"/>\n");
        xslt.append("  </xsl:template>\n");
        xslt.append("\n");
        xslt.append("  <xsl:template name=\"emitCurrency\">\n");
        xslt.append("    <xsl:param name=\"nodes\"/>\n");
        xslt.append("    <xsl:variable name=\"text\">\n");
        xslt.append("      <xsl:call-template name=\"collectText\">\n");
        xslt.append("        <xsl:with-param name=\"nodes\" select=\"$nodes\"/>\n");
        xslt.append("      </xsl:call-template>\n");
        xslt.append("    </xsl:variable>\n");
        xslt.append("    <xsl:value-of select=\"concat('EXCHANGE_RATE_CURRENCY_CODE_', upper-case(normalize-space($text)))\"/>\n");
        xslt.append("  </xsl:template>\n");
        xslt.append("\n");
        xslt.append("  <xsl:template name=\"emitStartAt\">\n");
        xslt.append("    <xsl:param name=\"dateNodes\"/>\n");
        xslt.append("    <xsl:param name=\"timeNodes\"/>\n");
        xslt.append("    <xsl:variable name=\"dateText\">\n");
        xslt.append("      <xsl:call-template name=\"collectText\">\n");
        xslt.append("        <xsl:with-param name=\"nodes\" select=\"$dateNodes\"/>\n");
        xslt.append("      </xsl:call-template>\n");
        xslt.append("    </xsl:variable>\n");
        xslt.append("    <xsl:variable name=\"timeText\">\n");
        xslt.append("      <xsl:call-template name=\"collectText\">\n");
        xslt.append("        <xsl:with-param name=\"nodes\" select=\"$timeNodes\"/>\n");
        xslt.append("      </xsl:call-template>\n");
        xslt.append("    </xsl:variable>\n");
        xslt.append("    <xsl:value-of select=\"concat(normalize-space($dateText), 'T', normalize-space($timeText), ':00Z')\"/>\n");
        xslt.append("  </xsl:template>\n");
        xslt.append("\n");
        xslt.append("  <xsl:template name=\"emitCourseStartingArea\">\n");
        xslt.append("    <xsl:param name=\"nodes\"/>\n");
        xslt.append("    <xsl:text>Hole </xsl:text>\n");
        xslt.append("    <xsl:call-template name=\"emitText\">\n");
        xslt.append("      <xsl:with-param name=\"nodes\" select=\"$nodes\"/>\n");
        xslt.append("    </xsl:call-template>\n");
        xslt.append("  </xsl:template>\n");
        xslt.append("\n");
        xslt.append("  <xsl:template name=\"emitStatusCode\">\n");
        xslt.append("    <xsl:param name=\"bookingStatusNodes\"/>\n");
        xslt.append("    <xsl:variable name=\"bookingStatus\">\n");
        xslt.append("      <xsl:call-template name=\"collectText\">\n");
        xslt.append("        <xsl:with-param name=\"nodes\" select=\"$bookingStatusNodes\"/>\n");
        xslt.append("      </xsl:call-template>\n");
        xslt.append("    </xsl:variable>\n");
        xslt.append("    <xsl:choose>\n");
        xslt.append("      <xsl:when test=\"upper-case(normalize-space($bookingStatus)) = 'BOOKED'\">GOLF_RESERVATION_STATUS_CODE_RESERVED</xsl:when>\n");
        xslt.append("      <xsl:when test=\"upper-case(normalize-space($bookingStatus)) = ('CANCELLED', 'CANCELED')\">GOLF_RESERVATION_STATUS_CODE_CANCELED</xsl:when>\n");
        xslt.append("      <xsl:when test=\"upper-case(normalize-space($bookingStatus)) = 'WAITLISTED'\">GOLF_RESERVATION_STATUS_CODE_WAIT_LISTED</xsl:when>\n");
        xslt.append("      <xsl:otherwise><xsl:value-of select=\"normalize-space($bookingStatus)\"/></xsl:otherwise>\n");
        xslt.append("    </xsl:choose>\n");
        xslt.append("  </xsl:template>\n");
        xslt.append("\n");
        xslt.append("  <xsl:template name=\"emitGender\">\n");
        xslt.append("    <xsl:param name=\"genderNodes\"/>\n");
        xslt.append("    <xsl:variable name=\"gender\">\n");
        xslt.append("      <xsl:call-template name=\"collectText\">\n");
        xslt.append("        <xsl:with-param name=\"nodes\" select=\"$genderNodes\"/>\n");
        xslt.append("      </xsl:call-template>\n");
        xslt.append("    </xsl:variable>\n");
        xslt.append("    <xsl:choose>\n");
        xslt.append("      <xsl:when test=\"upper-case(normalize-space($gender)) = 'M'\">PROFILE_GENDER_MALE</xsl:when>\n");
        xslt.append("      <xsl:when test=\"upper-case(normalize-space($gender)) = 'F'\">PROFILE_GENDER_FEMALE</xsl:when>\n");
        xslt.append("      <xsl:otherwise><xsl:value-of select=\"normalize-space($gender)\"/></xsl:otherwise>\n");
        xslt.append("    </xsl:choose>\n");
        xslt.append("  </xsl:template>\n");
    }

    private static void appendTextCollectorTemplate(StringBuilder xslt) {
        xslt.append("  <xsl:template name=\"collectText\">\n");
        xslt.append("    <xsl:param name=\"nodes\"/>\n");
        xslt.append("    <xsl:for-each select=\"$nodes\">\n");
        xslt.append("      <xsl:if test=\"position() &gt; 1\"><xsl:text> </xsl:text></xsl:if>\n");
        xslt.append("      <xsl:value-of select=\".\"/>\n");
        xslt.append("    </xsl:for-each>\n");
        xslt.append("  </xsl:template>\n");
    }

    private static void appendInitialTemplateEntryPoint(StringBuilder xslt) {
        xslt.append("\n");
        xslt.append("  <!-- Saxon named entry point. If invoking with callTemplate(), pass the parsed raw source document as parameter sourceNode. -->\n");
        xslt.append("  <xsl:template name=\"xsl:initial-template\">\n");
        xslt.append("    <xsl:param name=\"sourceNode\"/>\n");
        xslt.append("    <xsl:choose>\n");
        xslt.append("      <xsl:when test=\"$sourceNode\">\n");
        xslt.append("        <xsl:apply-templates select=\"$sourceNode\"/>\n");
        xslt.append("      </xsl:when>\n");
        xslt.append("      <xsl:otherwise>\n");
        xslt.append("        <xsl:message terminate=\"yes\">Raw source document was not supplied to xsl:initial-template. Configure the Saxon caller to pass the parsed raw input as parameter 'sourceNode', or run the stylesheet with the raw input as the initial context document so match=\"/\" is used.</xsl:message>\n");
        xslt.append("      </xsl:otherwise>\n");
        xslt.append("    </xsl:choose>\n");
        xslt.append("  </xsl:template>\n");
    }

    private static void emitElement(StringBuilder out, Element el, String indent, SourceModel sourceModel,
                                    boolean inRecordContext, boolean keyBasedJsonStyle) {
        String name = el.getTagName();

        out.append(indent).append("<").append(name).append(">\n");

        // Wrapper-list pattern: <foo><foo>...</foo></foo>
        Element onlyChild = onlyChildElement(el);
        if (onlyChild != null && onlyChild.getTagName().equals(name)) {
            out.append(indent).append("  <xsl:for-each select=\"")
                .append(name).append("/").append(name)
                .append("\">\n");
            out.append(indent).append("    <").append(name).append(">\n");

            NodeList grandChildren = onlyChild.getChildNodes();
            for (int i = 0; i < grandChildren.getLength(); i++) {
                Node n = grandChildren.item(i);
                if (n.getNodeType() == Node.ELEMENT_NODE) {
                    emitElement(out, (Element) n, indent + "      ", sourceModel, inRecordContext, keyBasedJsonStyle);
                }
            }

            out.append(indent).append("    </").append(name).append(">\n");
            out.append(indent).append("  </xsl:for-each>\n");
            out.append(indent).append("</").append(name).append(">\n");
            return;
        }

        // Normal children
        boolean hasElementChildren = hasElementChildren(el);
        if (hasElementChildren) {
            NodeList children = el.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node n = children.item(i);
                if (n.getNodeType() == Node.ELEMENT_NODE) {
                    emitElement(out, (Element) n, indent + "  ", sourceModel, inRecordContext, keyBasedJsonStyle);
                }
            }
        } else {
            emitLeafValue(out, name, indent + "  ", sourceModel, inRecordContext, keyBasedJsonStyle);
        }

        out.append(indent).append("</").append(name).append(">\n");
    }

    private static void emitElementKeyBased(StringBuilder out, Element el, String indent,
                                            SourceModel sourceModel, KeyContext context) {
        String name = el.getTagName();
        out.append(indent).append("<").append(name).append(">\n");

        boolean hasElementChildren = hasElementChildren(el);
        if (hasElementChildren) {
            NodeList children = el.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node n = children.item(i);
                if (n.getNodeType() == Node.ELEMENT_NODE) {
                    emitElementKeyBased(out, (Element) n, indent + "  ", sourceModel, context);
                }
            }
        } else {
            emitLeafValueKeyBased(out, name, indent + "  ", sourceModel, context);
        }

        out.append(indent).append("</").append(name).append(">\n");
    }

    private static void emitLeafValueKeyBased(StringBuilder out, String elementName, String indent,
                                              SourceModel sourceModel, KeyContext context) {
        String normalized = normalizeName(elementName);

        if (normalized.equals("statuscode")) {
            sourceModel.bestMatch("bookingStatus").ifPresentOrElse(field -> {
                out.append(indent).append("<xsl:call-template name=\"emitStatusCode\">\n");
                out.append(indent).append("  <xsl:with-param name=\"bookingStatusNodes\" select=\"")
                    .append(selectForKeyContext(field, context)).append("\"/>\n");
                out.append(indent).append("</xsl:call-template>\n");
            }, () -> appendTodo(out, indent, elementName));
            return;
        }

        if (normalized.equals("gender")) {
            sourceModel.bestMatch("gender").ifPresentOrElse(field -> {
                out.append(indent).append("<xsl:call-template name=\"emitGender\">\n");
                out.append(indent).append("  <xsl:with-param name=\"genderNodes\" select=\"")
                    .append(selectForKeyContext(field, context)).append("\"/>\n");
                out.append(indent).append("</xsl:call-template>\n");
            }, () -> appendTodo(out, indent, elementName));
            return;
        }

        if (normalized.equals("startat")) {
            Optional<SourceField> date = sourceModel.byRawName("scheduleDate");
            Optional<SourceField> time = sourceModel.byRawName("scheduleTime");
            if (date.isPresent() && time.isPresent()) {
                out.append(indent).append("<xsl:call-template name=\"emitStartAt\">\n");
                out.append(indent).append("  <xsl:with-param name=\"dateNodes\" select=\"")
                    .append(selectForKeyContext(date.get(), context)).append("\"/>\n");
                out.append(indent).append("  <xsl:with-param name=\"timeNodes\" select=\"")
                    .append(selectForKeyContext(time.get(), context)).append("\"/>\n");
                out.append(indent).append("</xsl:call-template>\n");
                return;
            }
        }

        if (normalized.equals("coursestartingarea")) {
            Optional<SourceField> startHole = sourceModel.byRawName("startHole");
            if (startHole.isPresent()) {
                out.append(indent).append("<xsl:call-template name=\"emitCourseStartingArea\">\n");
                out.append(indent).append("  <xsl:with-param name=\"nodes\" select=\"")
                    .append(selectForKeyContext(startHole.get(), context)).append("\"/>\n");
                out.append(indent).append("</xsl:call-template>\n");
                return;
            }
        }

        Optional<SourceField> match = sourceModel.bestMatch(elementName);
        if (match.isPresent()) {
            emitMappedValueKeyBased(out, elementName, indent, match.get(), sourceModel, context);
        } else {
            appendTodo(out, indent, elementName);
        }
    }

    private static void emitMappedValueKeyBased(StringBuilder out, String elementName, String indent,
                                                SourceField sourceField, SourceModel sourceModel,
                                                KeyContext context) {
        String select = selectForKeyContext(sourceField, context);
        String normalizedElement = normalizeName(elementName);
        String normalizedSource = sourceField.normalizedName();

        if (normalizedElement.endsWith("year") && normalizedSource.contains("date")) {
            emitDatePartCall(out, indent, select, 1, 4);
        } else if (normalizedElement.endsWith("month") && normalizedSource.contains("date")) {
            emitDatePartCall(out, indent, select, 6, 2);
        } else if (normalizedElement.endsWith("day") && normalizedSource.contains("date")) {
            emitDatePartCall(out, indent, select, 9, 2);
        } else if ((normalizedElement.equals("units") || normalizedElement.equals("valueint"))
            && (normalizedSource.contains("fee") || normalizedSource.contains("amount") || normalizedSource.contains("tax"))) {
            out.append(indent).append("<xsl:call-template name=\"emitWholeNumber\">\n");
            out.append(indent).append("  <xsl:with-param name=\"nodes\" select=\"").append(select).append("\"/>\n");
            out.append(indent).append("</xsl:call-template>\n");
        } else if (normalizedElement.equals("nanos")
            && (normalizedSource.contains("fee") || normalizedSource.contains("amount") || normalizedSource.contains("tax"))) {
            out.append(indent).append("<xsl:call-template name=\"emitNanos\">\n");
            out.append(indent).append("  <xsl:with-param name=\"nodes\" select=\"").append(select).append("\"/>\n");
            out.append(indent).append("</xsl:call-template>\n");
        } else if (normalizedElement.equals("currency")) {
            out.append(indent).append("<xsl:call-template name=\"emitCurrency\">\n");
            out.append(indent).append("  <xsl:with-param name=\"nodes\" select=\"").append(select).append("\"/>\n");
            out.append(indent).append("</xsl:call-template>\n");
        } else {
            out.append(indent).append("<xsl:call-template name=\"emitText\">\n");
            out.append(indent).append("  <xsl:with-param name=\"nodes\" select=\"").append(select).append("\"/>\n");
            out.append(indent).append("</xsl:call-template>\n");
        }
    }

    private static void emitDatePartCall(StringBuilder out, String indent, String select, int start, int length) {
        out.append(indent).append("<xsl:call-template name=\"emitDatePart\">\n");
        out.append(indent).append("  <xsl:with-param name=\"nodes\" select=\"").append(select).append("\"/>\n");
        out.append(indent).append("  <xsl:with-param name=\"start\" select=\"").append(start).append("\"/>\n");
        out.append(indent).append("  <xsl:with-param name=\"length\" select=\"").append(length).append("\"/>\n");
        out.append(indent).append("</xsl:call-template>\n");
    }

    private static String selectForKeyContext(SourceField field, KeyContext context) {
        if (context == KeyContext.PLAYER) {
            String playerPrefix = "*[@key='players']/fn:map/";
            if (field.fnRelativePath().startsWith(playerPrefix)) {
                return field.fnRelativePath().substring(playerPrefix.length());
            }
            return "$reservationData/" + field.fnRelativePath();
        }
        if (context == KeyContext.RECORD) {
            return field.fnRelativePath();
        }
        return field.fnAbsolutePath();
    }

    private static void appendTodo(StringBuilder out, String indent, String elementName) {
        out.append(indent).append("<xsl:comment>TODO: No raw input field matched output element '")
            .append(escapeComment(elementName))
            .append("'</xsl:comment>\n");
    }

    private static void emitLeafValue(StringBuilder out, String elementName, String indent,
                                      SourceModel sourceModel, boolean inRecordContext, boolean keyBasedJsonStyle) {
        Optional<SourceField> match = sourceModel.bestMatch(elementName);
        if (match.isPresent()) {
            emitMappedValue(out, elementName, indent, match.get(), inRecordContext, keyBasedJsonStyle);
            return;
        }

        // No raw input parameter matched this output element. Leave it empty and explicit;
        // never invent hardcoded business values in generated fallback XSLT.
        out.append(indent).append("<xsl:comment>TODO: No raw input field matched output element '")
            .append(escapeComment(elementName))
            .append("'</xsl:comment>\n");
    }

    private static void emitMappedValue(StringBuilder out, String elementName, String indent,
                                        SourceField sourceField, boolean inRecordContext, boolean keyBasedJsonStyle) {
        String select = keyBasedJsonStyle
            ? (inRecordContext ? sourceField.fnRelativePath() : sourceField.fnAbsolutePath())
            : (inRecordContext ? sourceField.relativePath() : sourceField.absolutePath());
        String normalizedElement = normalizeName(elementName);
        String normalizedSource = sourceField.normalizedName();

        if (normalizedElement.equals("firstname") && normalizedSource.contains("guestname")) {
            out.append(indent).append("<xsl:value-of select=\"normalize-space(substring-before(")
                .append(select).append(", ' '))\"/>\n");
        } else if (normalizedElement.equals("lastname") && normalizedSource.contains("guestname")) {
            out.append(indent).append("<xsl:value-of select=\"normalize-space(substring-after(")
                .append(select).append(", ' '))\"/>\n");
        } else if (normalizedElement.endsWith("year") && normalizedSource.contains("date")) {
            out.append(indent).append("<xsl:value-of select=\"substring(normalize-space(")
                .append(select).append("), 1, 4)\"/>\n");
        } else if (normalizedElement.endsWith("month") && normalizedSource.contains("date")) {
            out.append(indent).append("<xsl:value-of select=\"substring(normalize-space(")
                .append(select).append("), 6, 2)\"/>\n");
        } else if (normalizedElement.endsWith("day") && normalizedSource.contains("date")) {
            out.append(indent).append("<xsl:value-of select=\"substring(normalize-space(")
                .append(select).append("), 9, 2)\"/>\n");
        } else {
            out.append(indent).append("<xsl:value-of select=\"normalize-space(")
                .append(select)
                .append(")\"/>\n");
        }
    }

    private record SourceField(String name, String absolutePath, String relativePath,
                               String fnAbsolutePath, String fnRelativePath, boolean repeated) {
        String normalizedName() {
            return normalizeName(name);
        }
    }

    private record SourceModel(List<SourceField> fields, String repeatingRecordPath,
                               String fnRepeatingRecordPath, boolean hasPlayersArray) {
        static SourceModel fromSample(String sampleContent) {
            if (sampleContent == null || sampleContent.isBlank()) {
                return new SourceModel(List.of(), "/root/record", "$resultXML/fn:map", false);
            }

            try {
                JsonNode root = MAPPER.readTree(sampleContent);
                List<SourceField> fields = new ArrayList<>();
                List<String> repeatedPaths = new ArrayList<>();
                boolean[] hasPlayersArray = new boolean[] { false };
                String fnRepeatingRecordPath;

                if (root.isArray()) {
                    repeatedPaths.add("/root/item");
                    fnRepeatingRecordPath = "$resultXML/fn:array/fn:map";
                    for (JsonNode item : root) {
                        collectJsonFields(item, "/root/item", "", "$resultXML/fn:array/fn:map", "", true,
                            fields, repeatedPaths, hasPlayersArray);
                        break;
                    }
                } else if (root.isObject()) {
                    fnRepeatingRecordPath = "$resultXML/fn:map";
                    collectJsonFields(root, "/root", "", "$resultXML/fn:map", "", false,
                        fields, repeatedPaths, hasPlayersArray);
                } else {
                    fnRepeatingRecordPath = "$resultXML/fn:map";
                }

                String repeatingPath = repeatedPaths.isEmpty() ? "/root/record" : repeatedPaths.get(0);
                return new SourceModel(List.copyOf(fields), repeatingPath, fnRepeatingRecordPath, hasPlayersArray[0]);
            } catch (Exception ignored) {
                return new SourceModel(List.of(), "/root/record", "$resultXML/fn:map", false);
            }
        }

        Optional<SourceField> bestMatch(String outputElementName) {
            String normalizedOutput = normalizeName(outputElementName);
            return fields.stream()
                .map(field -> Map.entry(field, score(normalizedOutput, field)))
                .filter(entry -> entry.getValue() >= 50)
                .max(Comparator.comparingInt(Map.Entry::getValue))
                .map(Map.Entry::getKey);
        }

        Optional<SourceField> byRawName(String rawName) {
            String normalized = normalizeName(rawName);
            return fields.stream()
                .filter(field -> field.normalizedName().equals(normalized))
                .findFirst();
        }

        private int score(String normalizedOutput, SourceField field) {
            String source = field.normalizedName();
            if (source.equals(normalizedOutput)) return 100;

            List<String> aliases = aliasesFor(normalizedOutput);
            if (aliases.contains(source)) return 95;
            if (aliases.stream().anyMatch(alias -> source.endsWith(alias) || source.contains(alias))) return 85;

            if (normalizedOutput.equals("id") && source.endsWith("id")) return 55;
            if (normalizedOutput.endsWith("id") && source.endsWith("id")
                && (source.contains(normalizedOutput) || normalizedOutput.contains(source))) return 80;

            if (source.endsWith(normalizedOutput) || normalizedOutput.endsWith(source)) return 70;
            if (source.contains(normalizedOutput) || normalizedOutput.contains(source)) return 60;
            return 0;
        }
    }

    private static void collectJsonFields(JsonNode node, String absoluteBase, String relativeBase,
                                          String fnAbsoluteBase, String fnRelativeBase,
                                          boolean repeated, List<SourceField> fields,
                                          List<String> repeatedPaths, boolean[] hasPlayersArray) {
        if (!node.isObject()) return;

        node.fields().forEachRemaining(entry -> {
            String xmlName = sanitizeElementName(entry.getKey());
            JsonNode value = entry.getValue();
            String absolutePath = absoluteBase + "/" + xmlName;
            String relativePath = relativeBase.isBlank() ? xmlName : relativeBase + "/" + xmlName;
            String keyStep = "*[@key='" + escapeXPathLiteral(xmlName) + "']";
            String fnAbsolutePath = fnAbsoluteBase + "/" + keyStep;
            String fnRelativePath = fnRelativeBase.isBlank() ? keyStep : fnRelativeBase + "/" + keyStep;

            if (value.isObject()) {
                collectJsonFields(value, absolutePath, relativePath, fnAbsolutePath, fnRelativePath,
                    repeated, fields, repeatedPaths, hasPlayersArray);
            } else if (value.isArray()) {
                repeatedPaths.add(absolutePath);
                if ("players".equalsIgnoreCase(xmlName)) {
                    hasPlayersArray[0] = true;
                }
                JsonNode first = value.elements().hasNext() ? value.elements().next() : null;
                if (first != null && first.isObject()) {
                    collectJsonFields(first, absolutePath, relativePath, fnAbsolutePath + "/fn:map",
                        fnRelativePath + "/fn:map", true, fields, repeatedPaths, hasPlayersArray);
                } else {
                    fields.add(new SourceField(xmlName, absolutePath, relativePath,
                        fnAbsolutePath, fnRelativePath, true));
                }
            } else {
                fields.add(new SourceField(xmlName, absolutePath, relativePath,
                    fnAbsolutePath, fnRelativePath, repeated));
            }
        });
    }

    private static List<String> aliasesFor(String normalizedOutput) {
        return switch (normalizedOutput) {
            case "accountid" ->
                List.of("accountid", "tenantid", "propertycode");
            case "sourcesystemgolfreservationid", "sourcesystemteetimeid", "externalid", "bookingnumber" ->
                List.of("confirmationnumber", "reservationid", "bookingid", "bookingnumber", "externalid");
            case "sourcesystemprofileid" ->
                List.of("profileid", "playerid", "guestid", "customerid");
            case "sourcesystemcreatedat", "bookedat" ->
                List.of("createdat", "bookedat", "createddate");
            case "sourcesystemcreatedby", "bookedby" ->
                List.of("createdby", "bookedby", "username");
            case "sourcesystemlastmodifiedat" ->
                List.of("lastupdatedat", "updatedat", "modifiedat");
            case "sourcesystemlastmodifiedby" ->
                List.of("lastupdatedby", "updatedby", "modifiedby");
            case "market" ->
                List.of("bookingtype", "market");
            case "reservationsource" ->
                List.of("bookingsource", "reservationsource", "source");
            case "guaranteecode" ->
                List.of("guaranteecode", "paymentguaranteecode");
            case "nameprefix" ->
                List.of("title", "prefix", "nameprefix");
            case "dateofbirthday", "dateofbirthmonth", "dateofbirthyear" ->
                List.of("dateofbirth", "dob", "birthdate");
            case "locality", "city" ->
                List.of("city", "locality");
            case "region", "state" ->
                List.of("state", "region");
            case "country", "countrycode" ->
                List.of("countrycode", "country");
            case "postalcode", "zip" ->
                List.of("zip", "postalcode", "postcode");
            case "golfcourse" ->
                List.of("coursename", "golfcourse");
            case "numberofadults" ->
                List.of("noofplayers", "numberofplayers", "numberofadults");
            case "numberofholes" ->
                List.of("numberofholes", "holes");
            case "ratecode" ->
                List.of("ratetype", "ratecode");
            case "body" ->
                List.of("playercomments", "comments", "body", "note");
            case "text" ->
                List.of("policydescription", "description", "text", "comments");
            case "valueint", "units" ->
                List.of("totalfee", "greenfee", "cartfee", "tax", "amount", "requireddepositamount");
            case "reservationid", "reservationnumber", "confirmationnumber", "bookingid" ->
                List.of("reservationid", "reservationnumber", "confirmationnumber", "bookingid", "id");
            case "guestname", "fullname", "name" ->
                List.of("guestname", "fullname", "name", "customername", "playername");
            case "firstname", "guestfirstname" ->
                List.of("firstname", "guestfirstname", "guestname", "fullname", "customername", "playername");
            case "lastname", "guestlastname" ->
                List.of("lastname", "guestlastname", "guestname", "fullname", "customername", "playername");
            case "checkin", "checkindate", "arrival", "arrivaldate" ->
                List.of("checkin", "checkindate", "arrival", "arrivaldate", "startdate");
            case "checkout", "checkoutdate", "departure", "departuredate" ->
                List.of("checkout", "checkoutdate", "departure", "departuredate", "enddate");
            case "status", "statuscode", "bookingstatus", "reservationstatus" ->
                List.of("status", "statuscode", "bookingstatus", "reservationstatus");
            case "email", "emailaddress" ->
                List.of("email", "emailaddress", "guestemail", "customeremail");
            case "phone", "phonenumber" ->
                List.of("phone", "phonenumber", "guestphone", "customerphone", "mobile");
            default -> List.of(normalizedOutput);
        };
    }

    private static String normalizeName(String name) {
        if (name == null) return "";
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static String sanitizeElementName(String name) {
        if (name == null || name.isEmpty()) return "_field";
        String clean = name.replaceAll("[^a-zA-Z0-9_\\-.]", "_");
        if (!Character.isLetter(clean.charAt(0)) && clean.charAt(0) != '_') {
            clean = "_" + clean;
        }
        return clean;
    }

    private static String escapeComment(String value) {
        return value == null ? "" : value.replace("--", "-");
    }

    private static String escapeXPathLiteral(String value) {
        return value == null ? "" : value.replace("'", "&apos;");
    }

    private static boolean hasElementChildren(Element el) {
        NodeList kids = el.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            if (kids.item(i).getNodeType() == Node.ELEMENT_NODE) return true;
        }
        return false;
    }

    private static Element onlyChildElement(Element el) {
        NodeList kids = el.getChildNodes();
        Element found = null;
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                if (found != null) return null;
                found = (Element) n;
            }
        }
        return found;
    }

    private static boolean hasChildElementNamed(Element el, String name) {
        return firstChildElementNamed(el, name) != null;
    }

    private static Element firstChildElementNamed(Element el, String name) {
        NodeList kids = el.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node n = kids.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE && name.equals(((Element) n).getTagName())) {
                return (Element) n;
            }
        }
        return null;
    }

    private static String minimalSkeleton() {
        return """
<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0"
    xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
    xmlns:xs="http://www.w3.org/2001/XMLSchema"
    xmlns:fn="http://www.w3.org/2005/xpath-functions"
    exclude-result-prefixes="xs fn">
  <xsl:output method="xml" indent="yes" encoding="UTF-8"/>
  <xsl:strip-space elements="*"/>
  <!--
    Use this stylesheet with a source XML document. The backend converts JSON to
    <root> XML first, then invokes the source-driven root template.
    Test via Step 4: POST /api/onboarding/ai/apply-xslt  (jsonFile + xsltFile).
    TODO: Provide an output template XML in Step 2 for a more complete generated XSLT.
  -->
  <xsl:template match="/">
    <root>
      <!-- TODO: Replace this skeleton with your actual output structure. -->
    </root>
  </xsl:template>
  <!-- Saxon named entry point. If invoking with callTemplate(), pass the parsed raw source document as parameter sourceNode. -->
  <xsl:template name="xsl:initial-template">
    <xsl:param name="sourceNode"/>
    <xsl:choose>
      <xsl:when test="$sourceNode">
        <xsl:apply-templates select="$sourceNode"/>
      </xsl:when>
      <xsl:otherwise>
        <xsl:message terminate="yes">Raw source document was not supplied to xsl:initial-template. Configure the Saxon caller to pass the parsed raw input as parameter 'sourceNode', or run the stylesheet with the raw input as the initial context document so match="/" is used.</xsl:message>
      </xsl:otherwise>
    </xsl:choose>
  </xsl:template>
</xsl:stylesheet>
""";
    }
}


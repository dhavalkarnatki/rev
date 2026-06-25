package com.pms.selfservice.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;

/**
 * Converts a JSON string to XML following the assumed source XML rules used
 * by the XSLT generation pipeline:
 * <ul>
 *   <li>Root element is {@code <root>}</li>
 *   <li>JSON objects → child elements, keys become element names</li>
 *   <li>JSON arrays → repeated elements with the same parent key name</li>
 *   <li>JSON primitive values → text content of the element</li>
 * </ul>
 *
 * <p>The resulting XML is the source document expected by all generated XSLT stylesheets.</p>
 */
public final class JsonToXmlConverter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonToXmlConverter() {}

    /**
     * Converts a JSON string to an XML string with {@code <root>} as the document element.
     *
     * @param jsonInput raw JSON string (object or array)
     * @return well-formed XML string
     * @throws IOException if the JSON is not parseable
     */
    public static String convert(String jsonInput) throws IOException {
        JsonNode root = MAPPER.readTree(jsonInput);
        StringBuilder sb = new StringBuilder(512);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<root>\n");
        if (root.isArray()) {
            // Top-level array → wrap each item in <item>
            for (JsonNode item : root) {
                sb.append("  <item>\n");
                appendChildren(sb, item, "    ");
                sb.append("  </item>\n");
            }
        } else {
            appendChildren(sb, root, "  ");
        }
        sb.append("</root>\n");
        return sb.toString();
    }

    private static void appendChildren(StringBuilder sb, JsonNode node, String indent) {
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String elementName = sanitizeElementName(entry.getKey());
                JsonNode value = entry.getValue();

                if (value.isArray()) {
                    // Each array element becomes a repeated element with the same name
                    for (JsonNode item : value) {
                        sb.append(indent).append("<").append(elementName).append(">\n");
                        if (item.isObject() || item.isArray()) {
                            appendChildren(sb, item, indent + "  ");
                        } else {
                            sb.append(indent).append("  ")
                              .append(escapeXml(item.asText()))
                              .append("\n");
                        }
                        sb.append(indent).append("</").append(elementName).append(">\n");
                    }
                } else if (value.isObject()) {
                    sb.append(indent).append("<").append(elementName).append(">\n");
                    appendChildren(sb, value, indent + "  ");
                    sb.append(indent).append("</").append(elementName).append(">\n");
                } else if (value.isNull()) {
                    // Emit empty element for null values
                    sb.append(indent).append("<").append(elementName).append("/>\n");
                } else {
                    sb.append(indent).append("<").append(elementName).append(">")
                      .append(escapeXml(value.asText()))
                      .append("</").append(elementName).append(">\n");
                }
            }
        }
    }

    /**
     * Ensures an XML element name is valid: starts with a letter or underscore,
     * and contains only letters, digits, hyphens, underscores, or dots.
     */
    private static String sanitizeElementName(String name) {
        if (name == null || name.isEmpty()) return "_field";
        // Replace invalid characters with underscore
        String clean = name.replaceAll("[^a-zA-Z0-9_\\-.]", "_");
        // Must start with letter or underscore (not digit or hyphen)
        if (!Character.isLetter(clean.charAt(0)) && clean.charAt(0) != '_') {
            clean = "_" + clean;
        }
        return clean;
    }

    private static String escapeXml(String text) {
        if (text == null) return "";
        return text
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}


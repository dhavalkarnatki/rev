package com.pms.selfservice.integration.ai;

import org.springframework.util.StringUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic post-processor applied to every XSLT returned by the AI.
 *
 * <p>Guarantees that the generated stylesheet always has the canonical
 * namespace declarations from the reference XSLT regardless of what the AI
 * actually emits.  This is necessary because Gemini may or may not honour the
 * style-guide instructions in the prompt.</p>
 *
 * <p>Operations performed (in order):</p>
 * <ol>
 *   <li>Inject missing namespace attributes into {@code <xsl:stylesheet>}:
 *       {@code xmlns:xs}, {@code xmlns:fn}, {@code exclude-result-prefixes}</li>
 *   <li>Normalise {@code <xsl:output>} to include
 *       {@code method="xml" indent="yes" encoding="UTF-8"}</li>
 *   <li>Ensure {@code <xsl:strip-space elements="*"/>} follows the output declaration</li>
 *   <li>When a reference XSLT is provided, extract any additional namespace
 *       declarations from its {@code <xsl:stylesheet>} element and inject them too</li>
 * </ol>
 */
public final class XsltPostProcessor {

    // The three attributes we always want on xsl:stylesheet
    static final String NS_XSL   = "xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"";
    static final String NS_XS    = "xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"";
    static final String NS_FN    = "xmlns:fn=\"http://www.w3.org/2005/xpath-functions\"";
    static final String EXCL     = "exclude-result-prefixes=\"xs fn\"";

    /** Matches the entire {@code <xsl:stylesheet ...>} opening element (possibly multi-line). */
    private static final Pattern STYLESHEET_OPEN_PATTERN =
        Pattern.compile("<xsl:stylesheet(\\s[^>]*)?>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    /** Matches {@code <xsl:output .../>} or {@code <xsl:output ...>} */
    private static final Pattern OUTPUT_PATTERN =
        Pattern.compile("<xsl:output(\\s[^/]*)?(/?>)", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    /** Matches {@code <xsl:template ...>} opening elements. */
    private static final Pattern TEMPLATE_OPEN_PATTERN =
        Pattern.compile("<xsl:template(\\s[^>]*)?>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    private static final Pattern ROOT_MATCH_ATTR_PATTERN =
        Pattern.compile("\\smatch\\s*=\\s*(['\"])/\\1", Pattern.CASE_INSENSITIVE);

    private static final Pattern INITIAL_TEMPLATE_NAME_ATTR_PATTERN =
        Pattern.compile("\\sname\\s*=\\s*(['\"])xsl:initial-template\\1", Pattern.CASE_INSENSITIVE);

    private static final Pattern RESULT_MESSAGE_NAME_ATTR_PATTERN =
        Pattern.compile("\\sname\\s*=\\s*(['\"])resultMessage\\1", Pattern.CASE_INSENSITIVE);

    private XsltPostProcessor() {}

    /**
     * Normalises a generated XSLT string.
     *
     * @param xslt              the raw XSLT returned by the AI (may be null/blank)
     * @param referenceXsltContent optional reference XSLT uploaded by the user
     * @return normalised XSLT, or the original string if it cannot be parsed
     */
    public static String normalize(String xslt, String referenceXsltContent) {
        if (!StringUtils.hasText(xslt)) return xslt;

        String result = xslt;
        result = normalizeStylesheetElement(result, referenceXsltContent);
        result = normalizeInitialTemplateEntryPoint(result);
        result = normalizeXslOutput(result);
        result = ensureStripSpace(result);
        return result;
    }

    /**
     * Normalises a generated XSLT string with template type awareness.
     *
     * @param xslt              the raw XSLT returned by the AI (may be null/blank)
     * @param referenceXsltContent optional reference XSLT uploaded by the user
     * @param isJsonTemplate    true if the output template is JSON, false for XML
     * @return normalised XSLT, or the original string if it cannot be parsed
     */
    public static String normalize(String xslt, String referenceXsltContent, boolean isJsonTemplate) {
        if (!StringUtils.hasText(xslt)) return xslt;

        String result = xslt;
        result = normalizeStylesheetElement(result, referenceXsltContent);
        result = normalizeInitialTemplateEntryPoint(result);
        result = normalizeXslOutput(result, isJsonTemplate);
        result = ensureStripSpace(result);
        return result;
    }

    /**
     * Ensures Saxon tools that invoke {@code xsl:initial-template} can find an
     * entry point while keeping the real transform source-driven via {@code match="/"}.
     *
     * <p>The named template intentionally delegates to the root template. The caller
     * must still provide the raw JSON/XML source document as Saxon's context item;
     * without a source document no XSLT can map raw input parameters.</p>
     */
    private static String normalizeInitialTemplateEntryPoint(String xslt) {
        Matcher m = TEMPLATE_OPEN_PATTERN.matcher(xslt);
        StringBuilder out = new StringBuilder(xslt.length());
        boolean changed = false;
        boolean hasRootTemplate = false;
        boolean hasSeparateInitialTemplate = false;
        boolean hasResultMessageTemplate = false;
        boolean payloadJsonStyle = isPayloadJsonStyle(xslt);

        while (m.find()) {
            String tag = m.group();
            boolean rootTemplate = ROOT_MATCH_ATTR_PATTERN.matcher(tag).find();
            boolean initialTemplate = INITIAL_TEMPLATE_NAME_ATTR_PATTERN.matcher(tag).find();
            boolean resultMessageTemplate = RESULT_MESSAGE_NAME_ATTR_PATTERN.matcher(tag).find();
            hasRootTemplate = hasRootTemplate || rootTemplate;
            hasSeparateInitialTemplate = hasSeparateInitialTemplate || (initialTemplate && !rootTemplate);
            hasResultMessageTemplate = hasResultMessageTemplate || resultMessageTemplate;

            if (rootTemplate && initialTemplate) {
                String replacement = INITIAL_TEMPLATE_NAME_ATTR_PATTERN.matcher(tag).replaceFirst("");
                m.appendReplacement(out, Matcher.quoteReplacement(replacement));
                changed = true;
            }
        }

        if (!changed && (!hasRootTemplate || hasSeparateInitialTemplate)) return xslt;
        m.appendTail(out);

        String normalized = changed ? out.toString() : xslt;
        if (!hasRootTemplate || hasSeparateInitialTemplate) return normalized;

        int closePos = normalized.lastIndexOf("</xsl:stylesheet>");
        if (closePos < 0) return normalized;

        String entryPoint = payloadJsonStyle && hasResultMessageTemplate
            ? "\n  <!-- Saxon named entry point for payload-driven json-to-xml mappings. -->\n"
            + "  <xsl:template name=\"xsl:initial-template\">\n"
            + "    <xsl:call-template name=\"resultMessage\"/>\n"
            + "  </xsl:template>\n"
            : "\n  <!-- Saxon named entry point. If invoking with callTemplate(), pass the parsed raw source document as parameter sourceNode. -->\n"
            + "  <xsl:template name=\"xsl:initial-template\">\n"
            + "    <xsl:param name=\"sourceNode\"/>\n"
            + "    <xsl:choose>\n"
            + "      <xsl:when test=\"$sourceNode\">\n"
            + "        <xsl:apply-templates select=\"$sourceNode\"/>\n"
            + "      </xsl:when>\n"
            + "      <xsl:otherwise>\n"
            + "        <xsl:message terminate=\"yes\">Raw source document was not supplied to xsl:initial-template. Configure the Saxon caller to pass the parsed raw input as parameter 'sourceNode', or run the stylesheet with the raw input as the initial context document so match=\"/\" is used.</xsl:message>\n"
            + "      </xsl:otherwise>\n"
            + "    </xsl:choose>\n"
            + "  </xsl:template>\n";
        return normalized.substring(0, closePos) + entryPoint + normalized.substring(closePos);
    }

    private static boolean isPayloadJsonStyle(String xslt) {
        if (!StringUtils.hasText(xslt)) return false;
        return xslt.contains("json-to-xml($payload)")
            || (xslt.contains("<xsl:param name=\"payload\"") && xslt.contains("$resultXML"))
            || (xslt.contains("fn:array") && xslt.contains("fn:map") && xslt.contains("@key="));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Step 1 – Stylesheet element
    // ─────────────────────────────────────────────────────────────────────────

    private static String normalizeStylesheetElement(String xslt, String referenceXslt) {
        Matcher m = STYLESHEET_OPEN_PATTERN.matcher(xslt);
        if (!m.find()) return xslt;

        int tagStart = m.start();
        int tagEnd   = m.end();
        String existing = m.group();

        // Collect extra namespaces from the reference XSLT (if supplied)
        String extraNs = extractExtraNamespaces(referenceXslt, existing);

        // Decide which attributes need to be injected
        StringBuilder inject = new StringBuilder();
        if (!existing.contains("xmlns:xs="))              inject.append("\n    ").append(NS_XS);
        if (!existing.contains("xmlns:fn="))              inject.append("\n    ").append(NS_FN);
        if (StringUtils.hasText(extraNs))                inject.append("\n    ").append(extraNs);

        // Build a correct exclude-result-prefixes value
        String updatedExisting = existing;
        if (!existing.contains("exclude-result-prefixes=")) {
            inject.append("\n    ").append(EXCL);
        } else {
            // Ensure xs and fn are listed
            updatedExisting = ensureExcludeResultPrefixes(existing);
        }

        boolean erpChanged = !updatedExisting.equals(existing);
        if (inject.length() == 0 && !erpChanged) return xslt; // nothing to do

        // If only the exclude-result-prefixes value changed (no new attributes to inject),
        // replace the tag directly without rebuilding it.
        if (inject.length() == 0) {
            return xslt.substring(0, tagStart) + updatedExisting + xslt.substring(tagEnd);
        }

        // Insert the new attributes just before the closing '>' of the stylesheet tag
        String closingGt = updatedExisting.endsWith("/>") ? "/>" : ">";
        String withoutClose = updatedExisting.endsWith("/>")
            ? updatedExisting.substring(0, updatedExisting.length() - 2)
            : updatedExisting.substring(0, updatedExisting.length() - 1);

        String newTag = withoutClose + inject + closingGt;
        return xslt.substring(0, tagStart) + newTag + xslt.substring(tagEnd);
    }

    /**
     * Extracts any {@code xmlns:*} attribute from the reference XSLT's stylesheet element
     * that is NOT already present in the generated XSLT's stylesheet element.
     */
    private static String extractExtraNamespaces(String referenceXslt, String generatedTag) {
        if (!StringUtils.hasText(referenceXslt)) return "";

        Matcher m = STYLESHEET_OPEN_PATTERN.matcher(referenceXslt);
        if (!m.find()) return "";

        String refTag = m.group();
        // Extract all xmlns:xxx="..." pairs
        Pattern nsPattern = Pattern.compile("xmlns:[a-zA-Z0-9_]+=\"[^\"]*\"");
        Matcher nsMatcher = nsPattern.matcher(refTag);

        StringBuilder extra = new StringBuilder();
        while (nsMatcher.find()) {
            String ns = nsMatcher.group();
            String prefix = ns.substring(0, ns.indexOf('='));
            // Skip xsl (always present), xs and fn (added above), already present
            if (prefix.equals("xmlns:xsl") || prefix.equals("xmlns:xs") || prefix.equals("xmlns:fn")) continue;
            if (!generatedTag.contains(prefix)) {
                if (extra.length() > 0) extra.append("\n    ");
                extra.append(ns);
            }
        }
        return extra.toString();
    }

    /**
     * Ensures that "xs" and "fn" appear in an existing
     * {@code exclude-result-prefixes} attribute value.
     */
    private static String ensureExcludeResultPrefixes(String tag) {
        Pattern erp = Pattern.compile("exclude-result-prefixes=\"([^\"]*)\"");
        Matcher m = erp.matcher(tag);
        if (!m.find()) return tag;

        String current = m.group(1);
        boolean hasXs = current.contains("xs");
        boolean hasFn = current.contains("fn");
        if (hasXs && hasFn) return tag;

        String newVal = current.trim();
        if (!hasXs) newVal = (newVal.isEmpty() ? "xs" : newVal + " xs");
        if (!hasFn) newVal = (newVal.isEmpty() ? "fn" : newVal + " fn");

        return tag.substring(0, m.start()) +
               "exclude-result-prefixes=\"" + newVal + "\"" +
               tag.substring(m.end());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Step 2 – xsl:output
    // ─────────────────────────────────────────────────────────────────────────

    private static String normalizeXslOutput(String xslt) {
        return normalizeXslOutput(xslt, false);
    }

    private static String normalizeXslOutput(String xslt, boolean isJsonTemplate) {
        Matcher m = OUTPUT_PATTERN.matcher(xslt);
        if (!m.find()) {
            // No xsl:output at all — insert one after the stylesheet opening element
            Matcher sm = STYLESHEET_OPEN_PATTERN.matcher(xslt);
            if (sm.find()) {
                int pos = sm.end();
                String method = isJsonTemplate ? "text" : "xml";
                String indent = isJsonTemplate ? "no" : "yes";
                String insert = "\n  <xsl:output method=\"" + method + "\" indent=\"" + indent + "\" encoding=\"UTF-8\"/>";
                return xslt.substring(0, pos) + insert + xslt.substring(pos);
            }
            return xslt;
        }

        String existing = m.group();

        // Build a normalised replacement preserving existing attributes
        StringBuilder attrs = new StringBuilder();
        String expectedMethod = isJsonTemplate ? "text" : "xml";
        String expectedIndent = isJsonTemplate ? "no" : "yes";
        
        if (!existing.contains("method="))   attrs.append(" method=\"" + expectedMethod + "\"");
        if (!existing.contains("indent="))   attrs.append(" indent=\"" + expectedIndent + "\"");
        if (!existing.contains("encoding=")) attrs.append(" encoding=\"UTF-8\"");

        if (attrs.length() == 0) return xslt; // already complete

        // Insert new attributes before the closing /> or >
        String closing = existing.endsWith("/>") ? "/>" : ">";
        String withoutClose = existing.endsWith("/>")
            ? existing.substring(0, existing.length() - 2)
            : existing.substring(0, existing.length() - 1);
        withoutClose = withoutClose.stripTrailing();

        String newOutput = withoutClose + attrs + closing;
        return xslt.substring(0, m.start()) + newOutput + xslt.substring(m.end());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Step 3 – xsl:strip-space
    // ─────────────────────────────────────────────────────────────────────────

    private static String ensureStripSpace(String xslt) {
        if (xslt.contains("xsl:strip-space") || xslt.contains("xsl:preserve-space")) return xslt;

        // Insert after xsl:output if present, otherwise after stylesheet opening
        int insertPos = -1;
        Matcher om = OUTPUT_PATTERN.matcher(xslt);
        if (om.find()) {
            insertPos = om.end();
        } else {
            Matcher sm = STYLESHEET_OPEN_PATTERN.matcher(xslt);
            if (sm.find()) insertPos = sm.end();
        }

        if (insertPos < 0) return xslt;
        return xslt.substring(0, insertPos)
            + "\n  <xsl:strip-space elements=\"*\"/>"
            + xslt.substring(insertPos);
    }
}


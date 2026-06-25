package com.pms.selfservice.integration.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link XsltPostProcessor}.
 *
 * Scenarios covered:
 * 1. Stylesheet with NO namespaces → xs, fn and exclude-result-prefixes injected
 * 2. Stylesheet with xs already present → only fn and exclude injected
 * 3. Stylesheet with all namespaces already correct → returned unchanged
 * 4. Stylesheet with no xsl:output → one is inserted
 * 5. Stylesheet with xsl:output missing encoding → encoding added
 * 6. xsl:strip-space not present → inserted after output
 * 7. xsl:strip-space already present → not duplicated
 * 8. Null / blank input → returned as-is
 * 9. Reference XSLT with extra custom namespace → injected into generated XSLT
 * 10. exclude-result-prefixes present but missing xs/fn → values added
 */
class XsltPostProcessorTest {

    // ── helpers ──────────────────────────────────────────────────────────────

    private static final String MINIMAL_XSL =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
        "<xsl:stylesheet version=\"1.0\"\n" +
        "    xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\">\n" +
        "  <xsl:output method=\"xml\" indent=\"yes\" encoding=\"UTF-8\"/>\n" +
        "  <xsl:strip-space elements=\"*\"/>\n" +
        "  <xsl:template match=\"/\" name=\"xsl:initial-template\">\n" +
        "    <root/>\n" +
        "  </xsl:template>\n" +
        "</xsl:stylesheet>\n";

    private static final String CANONICAL_XSL =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
        "<xsl:stylesheet version=\"1.0\"\n" +
        "    xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"\n" +
        "    xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"\n" +
        "    xmlns:fn=\"http://www.w3.org/2005/xpath-functions\"\n" +
        "    exclude-result-prefixes=\"xs fn\">\n" +
        "  <xsl:output method=\"xml\" indent=\"yes\" encoding=\"UTF-8\"/>\n" +
        "  <xsl:strip-space elements=\"*\"/>\n" +
        "  <xsl:template match=\"/\" name=\"xsl:initial-template\">\n" +
        "    <root/>\n" +
        "  </xsl:template>\n" +
        "</xsl:stylesheet>\n";

    // ── test cases ────────────────────────────────────────────────────────────

    @Test
    void injectsXsAndFnNamespacesWhenMissing() {
        String result = XsltPostProcessor.normalize(MINIMAL_XSL, null);

        assertTrue(result.contains("xmlns:xs=\"http://www.w3.org/2001/XMLSchema\""),
            "Should inject xmlns:xs");
        assertTrue(result.contains("xmlns:fn=\"http://www.w3.org/2005/xpath-functions\""),
            "Should inject xmlns:fn");
        assertTrue(result.contains("exclude-result-prefixes="),
            "Should inject exclude-result-prefixes");
    }

    @Test
    void doesNotDuplicateNamespacesAlreadyPresent() {
        String result = XsltPostProcessor.normalize(CANONICAL_XSL, null);

        // Count occurrences — must appear exactly once
        assertEquals(1, countOccurrences(result, "xmlns:xs="),
            "xmlns:xs should appear exactly once");
        assertEquals(1, countOccurrences(result, "xmlns:fn="),
            "xmlns:fn should appear exactly once");
        assertEquals(1, countOccurrences(result, "exclude-result-prefixes="),
            "exclude-result-prefixes should appear exactly once");
    }

    @Test
    void addsXslOutputWhenMissing() {
        String noOutput =
            "<xsl:stylesheet version=\"1.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\">\n" +
            "  <xsl:template match=\"/\"><root/></xsl:template>\n" +
            "</xsl:stylesheet>\n";

        String result = XsltPostProcessor.normalize(noOutput, null);
        assertTrue(result.contains("<xsl:output"), "Should add xsl:output");
        assertTrue(result.contains("method=\"xml\""), "Output should have method=xml");
        assertTrue(result.contains("encoding=\"UTF-8\""), "Output should have encoding=UTF-8");
    }

    @Test
    void addsMissingEncodingOnExistingXslOutput() {
        String noEncoding =
            "<xsl:stylesheet version=\"1.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\">\n" +
            "  <xsl:output method=\"xml\" indent=\"yes\"/>\n" +
            "  <xsl:template match=\"/\"><root/></xsl:template>\n" +
            "</xsl:stylesheet>\n";

        String result = XsltPostProcessor.normalize(noEncoding, null);
        assertTrue(result.contains("encoding=\"UTF-8\""), "Should add encoding to existing xsl:output");
    }

    @Test
    void addsStripSpaceWhenMissing() {
        String noStrip =
            "<xsl:stylesheet version=\"1.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\">\n" +
            "  <xsl:output method=\"xml\" indent=\"yes\" encoding=\"UTF-8\"/>\n" +
            "  <xsl:template match=\"/\"><root/></xsl:template>\n" +
            "</xsl:stylesheet>\n";

        String result = XsltPostProcessor.normalize(noStrip, null);
        assertTrue(result.contains("xsl:strip-space"), "Should add xsl:strip-space");
        assertEquals(1, countOccurrences(result, "xsl:strip-space"),
            "xsl:strip-space should appear exactly once");
    }

    @Test
    void doesNotDuplicateStripSpaceAlreadyPresent() {
        String result = XsltPostProcessor.normalize(CANONICAL_XSL, null);
        assertEquals(1, countOccurrences(result, "xsl:strip-space"),
            "xsl:strip-space must not be duplicated");
    }

    @Test
    void nullInputReturnedAsIs() {
        assertNull(XsltPostProcessor.normalize(null, null));
    }

    @Test
    void blankInputReturnedAsIs() {
        assertEquals("   ", XsltPostProcessor.normalize("   ", null));
    }

    @Test
    void injectsCustomNamespaceFromReferenceXslt() {
        String refXslt =
            "<xsl:stylesheet version=\"1.0\"\n" +
            "    xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"\n" +
            "    xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"\n" +
            "    xmlns:fn=\"http://www.w3.org/2005/xpath-functions\"\n" +
            "    xmlns:custom=\"http://example.com/custom\"\n" +
            "    exclude-result-prefixes=\"xs fn\">\n" +
            "</xsl:stylesheet>";

        String result = XsltPostProcessor.normalize(MINIMAL_XSL, refXslt);
        assertTrue(result.contains("xmlns:custom=\"http://example.com/custom\""),
            "Should inject custom namespace from reference XSLT");
    }

    @Test
    void ensuresXsAndFnAddedToExistingExcludeResultPrefixes() {
        // Has exclude-result-prefixes but only lists 'abc'
        String partial =
            "<xsl:stylesheet version=\"1.0\"\n" +
            "    xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"\n" +
            "    xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"\n" +
            "    xmlns:fn=\"http://www.w3.org/2005/xpath-functions\"\n" +
            "    exclude-result-prefixes=\"abc\">\n" +
            "  <xsl:output method=\"xml\" indent=\"yes\" encoding=\"UTF-8\"/>\n" +
            "  <xsl:strip-space elements=\"*\"/>\n" +
            "  <xsl:template match=\"/\"><root/></xsl:template>\n" +
            "</xsl:stylesheet>\n";

        String result = XsltPostProcessor.normalize(partial, null);
        // The exclude-result-prefixes should now include xs and fn
        int erpIdx = result.indexOf("exclude-result-prefixes=");
        assertTrue(erpIdx >= 0);
        int endQuote = result.indexOf('"', result.indexOf('"', erpIdx) + 1);
        String erpValue = result.substring(result.indexOf('"', erpIdx) + 1, endQuote);
        assertTrue(erpValue.contains("xs"), "exclude-result-prefixes should include xs");
        assertTrue(erpValue.contains("fn"), "exclude-result-prefixes should include fn");
    }

    @Test
    void normalizesInitialTemplateToSeparateSaxonEntryPoint() {
        String sourceDependent =
            "<xsl:stylesheet version=\"1.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\">\n" +
            "  <xsl:template match=\"/\" name=\"xsl:initial-template\">\n" +
            "    <root><xsl:value-of select=\"normalize-space(/root/reservationId)\"/></root>\n" +
            "  </xsl:template>\n" +
            "</xsl:stylesheet>\n";

        String result = XsltPostProcessor.normalize(sourceDependent, null);

        assertTrue(result.contains("<xsl:template match=\"/\">"),
            "Root template should remain source-driven");
        assertTrue(result.contains("<xsl:template name=\"xsl:initial-template\">"),
            "Saxon callTemplate entry point should exist");
        assertTrue(result.contains("<xsl:param name=\"sourceNode\"/>"),
            "Saxon entry point should accept sourceNode parameter");
        assertTrue(result.contains("<xsl:apply-templates select=\"$sourceNode\"/>"),
            "Saxon entry point should never select / without context");
        assertFalse(result.contains("<xsl:apply-templates select=\"/\"/>"),
            "Saxon entry point must not evaluate / when callTemplate supplies no context item");
        assertTrue(result.contains("/root/reservationId"),
            "XPath expressions must be preserved");
    }

    @Test
    void payloadJsonStyleGetsResultMessageInitialTemplate() {
        String payloadStyle =
            "<xsl:stylesheet version=\"3.0\"\n" +
            "    xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"\n" +
            "    xmlns:fn=\"http://www.w3.org/2005/xpath-functions\">\n" +
            "  <xsl:param name=\"payload\"/>\n" +
            "  <xsl:variable name=\"resultXML\" select=\"json-to-xml($payload)\"/>\n" +
            "  <xsl:template name=\"resultMessage\" match=\"/\">\n" +
            "    <root><xsl:value-of select=\"$resultXML/fn:array/fn:map/*[@key='players']/fn:map/*[@key='firstName']\"/></root>\n" +
            "  </xsl:template>\n" +
            "</xsl:stylesheet>\n";

        String result = XsltPostProcessor.normalize(payloadStyle, null);

        assertAll("Payload json-to-xml stylesheets must remain callTemplate-safe",
            () -> assertTrue(result.contains("<xsl:template name=\"xsl:initial-template\">")),
            () -> assertTrue(result.contains("<xsl:call-template name=\"resultMessage\"/>")),
            () -> assertFalse(result.contains("sourceNode")),
            () -> assertFalse(result.contains("<xsl:apply-templates select=\"/\"/>")),
            () -> assertTrue(result.contains("json-to-xml($payload)")),
            () -> assertTrue(result.contains("*[@key='players']/fn:map/*[@key='firstName']"))
        );
    }

    @Test
    void fullPipelineProducesCanonicalNamespaces() {
        // Simulate what the AI might return: stylesheet with no extra namespaces
        String aiGenerated =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
            "<xsl:stylesheet version=\"1.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\">\n" +
            "  <xsl:output method=\"xml\" indent=\"yes\"/>\n" +
            "  <xsl:template match=\"/\" name=\"xsl:initial-template\">\n" +
            "    <reservations>\n" +
            "      <xsl:for-each select=\"/root/reservations/reservation\">\n" +
            "        <reservation>\n" +
            "          <id><xsl:value-of select=\"normalize-space(id)\"/></id>\n" +
            "        </reservation>\n" +
            "      </xsl:for-each>\n" +
            "    </reservations>\n" +
            "  </xsl:template>\n" +
            "</xsl:stylesheet>";

        String result = XsltPostProcessor.normalize(aiGenerated, null);

        assertAll("Canonical namespace checks",
            () -> assertTrue(result.contains("xmlns:xs=\"http://www.w3.org/2001/XMLSchema\""),
                "Must have xmlns:xs"),
            () -> assertTrue(result.contains("xmlns:fn=\"http://www.w3.org/2005/xpath-functions\""),
                "Must have xmlns:fn"),
            () -> assertTrue(result.contains("exclude-result-prefixes="),
                "Must have exclude-result-prefixes"),
            () -> assertTrue(result.contains("encoding=\"UTF-8\""),
                "Must have encoding=UTF-8 on xsl:output"),
            () -> assertTrue(result.contains("xsl:strip-space"),
                "Must have xsl:strip-space"),
            // Verify the actual template body is preserved
            () -> assertTrue(result.contains("xsl:for-each"),
                "Template body must be preserved"),
            () -> assertTrue(result.contains("normalize-space(id)"),
                "XPath expressions must be preserved")
        );
    }

    // ── helper ────────────────────────────────────────────────────────────────

    private static int countOccurrences(String text, String target) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(target, idx)) != -1) {
            count++;
            idx += target.length();
        }
        return count;
    }
}


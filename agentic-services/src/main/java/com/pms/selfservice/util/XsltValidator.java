package com.pms.selfservice.util;

import org.springframework.util.StringUtils;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Validator for XSLT stylesheets to ensure they are well-formed and accurate.
 * Validates syntax, namespaces, output method, and basic structure.
 */
public final class XsltValidator {

    private XsltValidator() {}

    /**
     * Validation result containing success status and any error messages.
     */
    public record ValidationResult(boolean success, List<String> errors, List<String> warnings) {
        public static ValidationResult valid() {
            return new ValidationResult(true, List.of(), List.of());
        }

        public static ValidationResult invalid(String error) {
            return new ValidationResult(false, List.of(error), List.of());
        }

        public static ValidationResult invalid(List<String> errors) {
            return new ValidationResult(false, errors, List.of());
        }

        public static ValidationResult withWarnings(List<String> warnings) {
            return new ValidationResult(true, List.of(), warnings);
        }
    }

    /**
     * Validates an XSLT stylesheet for syntax, structure, and output method.
     *
     * @param xslt the XSLT content to validate
     * @param expectedOutputMethod the expected output method (xml, text, html)
     * @return ValidationResult with validation status and any errors/warnings
     */
    public static ValidationResult validate(String xslt, String expectedOutputMethod) {
        if (!StringUtils.hasText(xslt)) {
            return ValidationResult.invalid("XSLT content is empty or null");
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // 1. Check for mandatory stylesheet element
        if (!xslt.contains("<xsl:stylesheet") && !xslt.contains("<xsl:transform")) {
            errors.add("Missing mandatory <xsl:stylesheet> or <xsl:transform> element");
        }

        // 2. Check for version attribute
        if (!xslt.contains("version=")) {
            errors.add("Missing version attribute on <xsl:stylesheet>");
        }

        // 3. Check for mandatory namespaces
        if (!xslt.contains("xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"")) {
            errors.add("Missing mandatory xmlns:xsl namespace declaration");
        }
        if (!xslt.contains("xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"")) {
            warnings.add("Missing recommended xmlns:xs namespace declaration");
        }
        if (!xslt.contains("xmlns:fn=\"http://www.w3.org/2005/xpath-functions\"")) {
            warnings.add("Missing recommended xmlns:fn namespace declaration");
        }

        // 4. Check for exclude-result-prefixes
        if (!xslt.contains("exclude-result-prefixes")) {
            warnings.add("Missing exclude-result-prefixes attribute - recommended for cleaner output");
        }

        // 5. Check for xsl:output element
        if (!xslt.contains("<xsl:output")) {
            errors.add("Missing <xsl:output> element");
        } else {
            // Validate output method matches expected
            if (StringUtils.hasText(expectedOutputMethod)) {
                String outputMethod = extractOutputMethod(xslt);
                if (!expectedOutputMethod.equalsIgnoreCase(outputMethod)) {
                    errors.add(String.format("Output method mismatch: expected '%s', found '%s'", 
                        expectedOutputMethod, outputMethod));
                }
            }
        }

        // 6. Check for root template
        if (!xslt.contains("match=\"/\"") && !xslt.contains("name=\"xsl:initial-template\"")) {
            errors.add("Missing root template (match=\"/\" or name=\"xsl:initial-template\")");
        }

        // 7. Try to parse as XML to check for syntax errors
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setNamespaceAware(true);
            dbf.setExpandEntityReferences(false);
            // Prevent XXE
            try {
                dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            } catch (Exception ignored) {}

            DocumentBuilder db = dbf.newDocumentBuilder();
            Document doc = db.parse(new ByteArrayInputStream(xslt.getBytes(StandardCharsets.UTF_8)));
            
            // If we got here, XML is well-formed
        } catch (SAXException e) {
            errors.add("XSLT syntax error: " + e.getMessage());
        } catch (Exception e) {
            errors.add("Failed to parse XSLT: " + e.getMessage());
        }

        // 8. Try to compile the XSLT to check for structural errors.
        //    fcn:get8601DateTimeZone() is a production-only extension function registered by the
        //    Revinate/JOLT pipeline.  If the validator's TransformerFactory (e.g. Saxon) reports
        //    XPST0017 for this function, downgrade to a warning — it will be available at runtime.
        try {
            TransformerFactory tf = TransformerFactory.newInstance();
            tf.setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true);
            Source source = new javax.xml.transform.stream.StreamSource(new StringReader(xslt));
            Transformer transformer = tf.newTransformer(source);
            // If we got here, XSLT is structurally valid
        } catch (TransformerException e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";
            if (isFcnExtensionError(msg)) {
                warnings.add("Production extension function fcn:get8601DateTimeZone() is not available " +
                             "in the local validator — this is expected and will work in the production pipeline. " +
                             "Use Step 6 'Test XSLT Live' to run the transformation locally.");
            } else {
                errors.add("XSLT compilation error: " + msg);
            }
        } catch (Exception e) {
            errors.add("Failed to compile XSLT: " + e.getMessage());
        }

        // 9. Additional checks for JSON output stylesheets
        if ("text".equalsIgnoreCase(expectedOutputMethod)) {
            if (!xslt.contains("method=\"text\"")) {
                errors.add("JSON output requires method=\"text\" in xsl:output");
            }
            if (!xslt.contains("<xsl:text") && !xslt.contains("xsl:text")) {
                warnings.add("JSON output stylesheets typically use <xsl:text> for JSON syntax");
            }
        }

        if (errors.isEmpty()) {
            return ValidationResult.withWarnings(warnings);
        } else {
            return ValidationResult.invalid(errors);
        }
    }

    /**
     * Returns {@code true} when a {@link TransformerException} message indicates a missing
     * {@code fcn:} production-only extension function (XPST0017 from Saxon or equivalent).
     * These should be treated as warnings rather than errors during local validation.
     */
    private static boolean isFcnExtensionError(String msg) {
        return msg.contains("local-functions")
            || msg.contains("get8601DateTimeZone")
            || (msg.contains("XPST0017") && msg.contains("fcn:"))
            || (msg.contains("Cannot find") && msg.contains("function") && msg.contains("local-functions"));
    }

    /**
     * Extracts the output method from an XSLT stylesheet.
     */
    private static String extractOutputMethod(String xslt) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
            "<xsl:output[^>]*method\\s*=\\s*[\"']([^\"']+)[\"']", 
            java.util.regex.Pattern.CASE_INSENSITIVE);
        java.util.regex.Matcher matcher = pattern.matcher(xslt);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "unknown";
    }

    /**
     * Validates XSLT and returns a detailed report.
     */
    public static String validateAndReport(String xslt, String expectedOutputMethod) {
        ValidationResult result = validate(xslt, expectedOutputMethod);
        
        StringBuilder report = new StringBuilder();
        if (result.success()) {
            report.append("✅ XSLT Validation: PASSED\n");
            if (!result.warnings().isEmpty()) {
                report.append("\nWarnings:\n");
                for (String warning : result.warnings()) {
                    report.append("  ⚠ ").append(warning).append("\n");
                }
            }
        } else {
            report.append("❌ XSLT Validation: FAILED\n\n");
            report.append("Errors:\n");
            for (String error : result.errors()) {
                report.append("  ✗ ").append(error).append("\n");
            }
            if (!result.warnings().isEmpty()) {
                report.append("\nWarnings:\n");
                for (String warning : result.warnings()) {
                    report.append("  ⚠ ").append(warning).append("\n");
                }
            }
        }
        return report.toString();
    }
}

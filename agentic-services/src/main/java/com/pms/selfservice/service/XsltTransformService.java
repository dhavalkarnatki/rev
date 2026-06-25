package com.pms.selfservice.service;

import com.pms.selfservice.util.Get8601DateTimeZoneFunction;
import com.pms.selfservice.util.JsonToXmlConverter;
import lombok.extern.slf4j.Slf4j;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.QName;
import net.sf.saxon.s9api.Serializer;
import net.sf.saxon.s9api.XdmAtomicValue;
import net.sf.saxon.s9api.XsltCompiler;
import net.sf.saxon.s9api.XsltExecutable;
import net.sf.saxon.s9api.Xslt30Transformer;
import net.sf.saxon.s9api.SaxonApiException;
import org.springframework.stereotype.Service;

import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Map;

/**
 * Applies a generated XSLT stylesheet to a JSON input.
 *
 * <p><b>XSLT 3.0 path</b> (Golf, SPA and any {@code version="3.0"} stylesheet): routed to
 * Saxon HE.  The raw JSON string is passed as the stylesheet parameter {@code $payload} so that
 * {@code json-to-xml($payload)} inside the stylesheet works correctly.  The production extension
 * function {@code fcn:get8601DateTimeZone()} is registered as a local stub that normalises ISO
 * datetime strings to UTC.</p>
 *
 * <p><b>XSLT 1.x path</b> (Room Reservation and any non-3.0 stylesheet): JSON is first
 * pre-converted to XML via {@link JsonToXmlConverter} and then processed by the JDK built-in
 * XALAN transformer — unchanged from the original implementation.</p>
 */
@Slf4j
@Service
public class XsltTransformService {

    /**
     * Applies {@code xsltContent} to {@code jsonInput}.
     * Automatically selects Saxon (XSLT 3.0) or JDK XALAN (XSLT 1.x) based on the stylesheet
     * version declaration.
     */
    public String applyXsltToJson(String jsonInput, String xsltContent) throws Exception {
        if (isXslt30(xsltContent)) {
            log.debug("XSLT 3.0 stylesheet detected — routing to Saxon processor");
            return applyXslt30WithSaxon(jsonInput, xsltContent);
        }
        log.debug("XSLT 1.x stylesheet detected — routing to JDK XALAN processor");
        return applyXslt1xWithJdk(jsonInput, xsltContent);
    }

    // ── XSLT 3.0 via Saxon ────────────────────────────────────────────────────

    private String applyXslt30WithSaxon(String jsonInput, String xsltContent) throws Exception {
        Processor processor = buildSaxonProcessor();

        XsltCompiler compiler = processor.newXsltCompiler();
        XsltExecutable executable = compiler.compile(new StreamSource(new StringReader(xsltContent)));

        Xslt30Transformer transformer = executable.load30();

        transformer.setStylesheetParameters(Map.of(
            new QName("payload"), new XdmAtomicValue(jsonInput)
        ));

        StringWriter out = new StringWriter();
        Serializer serializer = processor.newSerializer(out);
        transformer.transform(new StreamSource(new StringReader("<root/>")), serializer);

        String result = out.toString();
        log.debug("Saxon XSLT 3.0 transformation complete, output length={}", result.length());
        return result;
    }

    /**
     * Builds a Saxon {@link Processor} with the production-only {@code fcn:} extension
     * functions registered as local stubs.
     *
     * <p>{@link Get8601DateTimeZoneFunction} extends {@code ExtensionFunctionDefinition}
     * (lower-level internal API) rather than the S9 {@code ExtensionFunction} interface,
     * so it must be registered via {@code getUnderlyingConfiguration()}.</p>
     */
    private Processor buildSaxonProcessor() {
        Processor processor = new Processor(false);
        processor.getUnderlyingConfiguration().registerExtensionFunction(new Get8601DateTimeZoneFunction());
        return processor;
    }

    // ── XSLT 1.x via JDK XALAN ───────────────────────────────────────────────

    private String applyXslt1xWithJdk(String jsonInput, String xsltContent) throws Exception {
        String xmlInput = JsonToXmlConverter.convert(jsonInput);
        log.debug("JSON→XML conversion result (length={}):\n{}", xmlInput.length(), xmlInput);

        TransformerFactory factory = TransformerFactory.newInstance(
                "com.sun.org.apache.xalan.internal.xsltc.trax.TransformerFactoryImpl",
                Thread.currentThread().getContextClassLoader());

        Source xsltSource = new StreamSource(new StringReader(xsltContent));
        Transformer transformer;
        try {
            transformer = factory.newTransformer(xsltSource);
        } catch (Exception ex) {
            log.warn("JDK TransformerFactory unavailable ({}), falling back to default", ex.getMessage());
            factory = TransformerFactory.newInstance();
            transformer = factory.newTransformer(new StreamSource(new StringReader(xsltContent)));
        }

        Source xmlSource = new StreamSource(new StringReader(xmlInput));
        StringWriter out = new StringWriter();
        transformer.transform(xmlSource, new StreamResult(out));

        String result = out.toString();
        log.debug("XSLT 1.x transformation complete, output length={}", result.length());
        return result;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private boolean isXslt30(String xsltContent) {
        return xsltContent.contains("version=\"3.0\"") || xsltContent.contains("version='3.0'");
    }
}


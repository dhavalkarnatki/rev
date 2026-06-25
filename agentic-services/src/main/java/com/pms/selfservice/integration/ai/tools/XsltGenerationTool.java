package com.pms.selfservice.integration.ai.tools;

import com.pms.selfservice.domain.enums.InputFormat;
import com.pms.selfservice.domain.model.AgentContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Produces XSLT / transformation hint suggestions based on input format.
 * Gemini will elaborate on these hints in the final analysis.
 */
@Component
public class XsltGenerationTool implements AgentTool {

    @Override
    public String getName() {
        return "XsltGenerationTool";
    }

    @Override
    public Object execute(AgentContext context) {
        InputFormat format = context.getInputFormat();
        List<String> hints = new ArrayList<>();

        if (format == null) {
            return Map.of("hints", List.of("InputFormat not specified — cannot generate transformation hints"));
        }

        switch (format) {
            case JSON -> {
                hints.add("Use Jackson ObjectMapper or Jolt for JSON-to-JSON transformation");
                hints.add("Consider flattening nested objects (e.g. guest.address.city → guestCity)");
                hints.add("Normalise date fields to ISO 8601 UTC (yyyy-MM-dd'T'HH:mm:ss'Z')");
                hints.add("Coerce numeric strings to proper number types before mapping");
                hints.add("Strip null/empty fields to reduce payload size");
            }
            case CSV -> {
                hints.add("Parse CSV with RFC 4180 compliance (handle quoted commas, CRLF)");
                hints.add("Map header row to canonical field names using the mapping hints");
                hints.add("Handle missing/empty columns with default values or skip logic");
                hints.add("Detect and convert date formats (MM/dd/yyyy, dd-MM-yyyy → ISO 8601)");
                hints.add("Consider using Apache Commons CSV or OpenCSV for robust parsing");
            }
            case TEXT -> {
                hints.add("Identify record delimiter (newline, pipe, tab, fixed-width)");
                hints.add("Use regex capture groups to extract key fields");
                hints.add("Consider converting TEXT → CSV as an intermediate step");
                hints.add("Validate line count and column consistency before processing");
            }
        }

        return Map.of("inputFormat", format.name(), "transformationHints", hints);
    }
}


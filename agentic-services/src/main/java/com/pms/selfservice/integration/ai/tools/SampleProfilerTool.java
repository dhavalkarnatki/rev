package com.pms.selfservice.integration.ai.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.domain.enums.InputFormat;
import com.pms.selfservice.domain.model.AgentContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.*;

/**
 * Analyses the uploaded sample file content to detect fields and data types.
 * Runs entirely in Java — no AI call needed for basic schema profiling.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SampleProfilerTool implements AgentTool {

    private final ObjectMapper objectMapper;

    @Override
    public String getName() {
        return "SampleProfilerTool";
    }

    @Override
    public Object execute(AgentContext context) {
        Map<String, Object> result = new LinkedHashMap<>();

        if (!StringUtils.hasText(context.getSampleContent())) {
            result.put("status", "NO_SAMPLE");
            result.put("message", "No sample file provided");
            return result;
        }

        result.put("fileName", context.getSampleFileName());
        result.put("fileSizeBytes", context.getSampleFileSizeBytes());
        result.put("inputFormat", context.getInputFormat());

        InputFormat format = context.getInputFormat();
        if (format == null) format = detectFormat(context.getSampleContent(), context.getSampleFileName());
        result.put("detectedFormat", format);

        switch (format) {
            case JSON -> profileJson(context.getSampleContent(), result);
            case CSV  -> profileCsv(context.getSampleContent(), result);
            default   -> profileText(context.getSampleContent(), result);
        }
        return result;
    }

    private void profileJson(String content, Map<String, Object> result) {
        try {
            JsonNode root = objectMapper.readTree(content);
            JsonNode sample = root.isArray() ? root.get(0) : root;
            List<Map<String, String>> fields = new ArrayList<>();
            if (sample != null) {
                sample.fieldNames().forEachRemaining(name -> {
                    JsonNode val = sample.get(name);
                    fields.add(Map.of("name", name, "type", detectJsonType(val)));
                });
            }
            result.put("status", "OK");
            result.put("detectedFields", fields);
            result.put("recordCount", root.isArray() ? root.size() : 1);
        } catch (Exception e) {
            result.put("status", "PARSE_ERROR");
            result.put("error", "Could not parse JSON: " + e.getMessage());
        }
    }

    private void profileCsv(String content, Map<String, Object> result) {
        String[] lines = content.split("\n", -1);
        if (lines.length == 0) {
            result.put("status", "EMPTY");
            return;
        }
        String[] headers = lines[0].split(",");
        List<String> headerList = Arrays.stream(headers).map(String::trim).toList();
        result.put("status", "OK");
        result.put("detectedFields", headerList);
        result.put("headerCount", headerList.size());
        result.put("sampleRowCount", Math.max(0, lines.length - 1));
    }

    private void profileText(String content, Map<String, Object> result) {
        result.put("status", "OK");
        result.put("lineCount", content.lines().count());
        result.put("charCount", content.length());
        result.put("note", "TEXT format — field extraction requires manual review or AI assistance");
    }

    private InputFormat detectFormat(String content, String filename) {
        if (filename != null) {
            String lower = filename.toLowerCase();
            if (lower.endsWith(".json")) return InputFormat.JSON;
            if (lower.endsWith(".csv"))  return InputFormat.CSV;
        }
        String trimmed = content.trim();
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) return InputFormat.JSON;
        return InputFormat.CSV;
    }

    private String detectJsonType(JsonNode node) {
        if (node == null || node.isNull()) return "null";
        if (node.isBoolean())   return "boolean";
        if (node.isNumber())    return "number";
        if (node.isArray())     return "array";
        if (node.isObject())    return "object";
        return "string";
    }
}


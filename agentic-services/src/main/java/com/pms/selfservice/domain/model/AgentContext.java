package com.pms.selfservice.domain.model;

import com.pms.selfservice.domain.enums.*;
import lombok.Builder;
import lombok.Value;

import java.util.List;
import java.util.Map;

/**
 * Context object passed to the AI orchestrator.
 * Aggregates submission metadata + pre-computed tool results.
 */
@Value
@Builder
public class AgentContext {
    String submissionId;
    String propertyName;
    String propertyCode;
    PmsType pmsType;
    ConnectivityMethod connectivityMethod;
    InputFormat inputFormat;
    List<DataType> dataTypes;
    Frequency frequency;
    String notes;

    // Sample file metadata
    String sampleFileName;
    long sampleFileSizeBytes;
    String sampleContent;       // first N chars of file content

    // Optional output template (target) provided by user to guide XSLT generation
    String outputTemplateFileName;
    long outputTemplateFileSizeBytes;
    String outputTemplateContent;
    OutputTemplateType outputTemplateType;  // XML or JSON

    // Optional reference XSLT uploaded by user as a style/pattern guide for generation
    String referenceXsltFileName;
    String referenceXsltContent;

    // Pre-computed tool results keyed by tool name
    @Builder.Default
    Map<String, Object> toolResults = Map.of();

    /**
     * Enum representing the type of output template (XML or JSON).
     * This determines whether the generated XSLT should output XML or JSON.
     */
    public enum OutputTemplateType {
        XML, JSON
    }
}

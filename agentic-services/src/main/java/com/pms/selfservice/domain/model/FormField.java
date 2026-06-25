package com.pms.selfservice.domain.model;

import com.pms.selfservice.domain.enums.FieldType;
import lombok.Builder;
import lombok.Value;

import java.util.List;
import java.util.Map;

/**
 * Represents a single dynamic form field returned in the form schema response.
 * Immutable — built via builder pattern to keep construction readable.
 */
@Value
@Builder
public class FormField {

    /** Unique machine name used as payload key */
    String name;

    /** Human-readable label for UI display */
    String label;

    /** Input type hint for the UI */
    FieldType type;

    /** Whether the field must be provided */
    boolean required;

    /** Help text / tooltip */
    String description;

    /** Placeholder text */
    String placeholder;

    /** Allowed values for ENUM / MULTI_ENUM types */
    @Builder.Default
    List<String> allowedValues = List.of();

    /** Regex validation pattern (client-side hint) */
    String validationPattern;

    /** Default value (serialized as string for simplicity) */
    String defaultValue;

    /** UI grouping: PROPERTY_INFO, CONNECTIVITY, AUTH, DATA_CONFIG, SFTP_DETAILS */
    String group;

    /**
     * If set, this field is only shown when another field equals a specific value.
     * Format: "fieldName=VALUE"  e.g. "authMethod=API_KEY"
     */
    String showWhen;

    /** Whether the value should be masked in logs / responses */
    boolean sensitive;

    /** Extension metadata for custom PMS types */
    @Builder.Default
    Map<String, Object> metadata = Map.of();
}


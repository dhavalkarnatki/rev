package com.pms.selfservice.integration.ai.mapping;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Represents a mapping between a source JSON field and a target XSLT placeholder.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FieldMapping {
    
    private String sourceJsonPath;      // e.g., reservation.confirmationCode
    private String targetXsltPath;      // e.g., /roomReservation/confirmationCode
    private String placeholderName;     // e.g., SOURCE_CONFIRMATION_CODE_PATH
    private String generatedXPath;      // e.g., /root/reservations/fn:map[@key='RESERVATION']/fn:string[@key='confirmationCode']
    private double confidenceScore;     // 0.0 to 1.0
    private MappingStatus status;        // CONFIDENT, UNCERTAIN, UNMAPPED
    private String transformationLogic; // e.g., normalize-space()
    private java.util.List<String> semanticKeywords; // Keywords used for matching

    public enum MappingStatus {
        CONFIDENT,      // High confidence mapping
        UNCERTAIN,      // Low confidence, needs verification
        UNMAPPED        // No mapping found
    }

    public FieldMapping(String placeholderName) {
        this.placeholderName = placeholderName;
        this.status = MappingStatus.UNMAPPED;
        this.confidenceScore = 0.0;
    }

    public boolean isConfident() {
        return status == MappingStatus.CONFIDENT && confidenceScore >= 0.7;
    }

    public boolean isMapped() {
        return status != MappingStatus.UNMAPPED;
    }
}

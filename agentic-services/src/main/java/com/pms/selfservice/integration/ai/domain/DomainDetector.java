package com.pms.selfservice.integration.ai.domain;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.integration.ai.xslt.JsonSchemaAnalysis;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Detects the business domain from JSON structure using semantic analysis.
 * Determines whether the JSON represents Room Reservation, SPA, FOLIO, etc.
 */
@Slf4j
@Component
public class DomainDetector {

    private final ObjectMapper objectMapper;

    public DomainDetector(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Detects the business domain from JSON content.
     * Always runs full scoring across all domains and returns a rich result
     * including the detected domain, per-domain scores, detection method,
     * and any exclusive field matches — used for mismatch reporting.
     */
    public DomainDetectionResult detectDomain(String jsonContent) {
        try {
            JsonNode root = objectMapper.readTree(jsonContent);
            JsonSchemaAnalysis schema = analyzeSchema(root);
            Set<String> fieldNames = schema.getFieldNames();

            // Always compute all scores (needed for mismatch reporting)
            Map<BusinessDomain, Double> scores = computeAllScores(schema);

            // ── Layer 1: Exclusive field match ────────────────────────────────
            // Fields that CANNOT appear in any other domain — immediate confident return.
            // To add a new domain: add its exclusive fields here.

            Set<String> spaExcl = findMatchedExclusiveFields(fieldNames,
                "spa_name", "spa_revenue", "spa_treatment_booked", "treatment_location");
            if (!spaExcl.isEmpty()) {
                log.info("Detected SPA_RESERVATION — exclusive fields: {}", spaExcl);
                return new DomainDetectionResult(BusinessDomain.SPA_RESERVATION, scores, "EXCLUSIVE_FIELD", spaExcl);
            }

            Set<String> golfExcl = findMatchedExclusiveFields(fieldNames,
                "tee_time", "golf_course", "handicap", "green_fee",
                "course_starting_area", "number_of_holes", "course_name");
            if (!golfExcl.isEmpty()) {
                log.info("Detected GOLF — exclusive fields: {}", golfExcl);
                return new DomainDetectionResult(BusinessDomain.GOLF_RESERVATION, scores, "EXCLUSIVE_FIELD", golfExcl);
            }

            Set<String> restaurantExcl = findMatchedExclusiveFields(fieldNames,
                "table_number", "covers", "menu_item", "dining_time", "seating_time");
            if (!restaurantExcl.isEmpty()) {
                log.info("Detected RESTAURANT — exclusive fields: {}", restaurantExcl);
                return new DomainDetectionResult(BusinessDomain.RESTAURANT, scores, "EXCLUSIVE_FIELD", restaurantExcl);
            }

            Set<String> folioExcl = findMatchedExclusiveFields(fieldNames,
                "folio_number", "posting_code", "ledger", "settlement_code");
            if (!folioExcl.isEmpty()) {
                log.info("Detected FOLIO — exclusive fields: {}", folioExcl);
                return new DomainDetectionResult(BusinessDomain.FOLIO, scores, "EXCLUSIVE_FIELD", folioExcl);
            }

            // ── Layer 2: Scoring-based detection ──────────────────────────────
            BusinessDomain best = scores.entrySet().stream()
                .filter(e -> e.getValue() > 0.3)
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(BusinessDomain.OTHER);

            DomainDetectionResult result = new DomainDetectionResult(
                best, scores, "SCORING", Collections.emptySet());
            log.info("Domain detection via scoring:\n{}", result.buildScoreSummary());
            return result;

        } catch (Exception e) {
            log.error("Failed to detect domain from JSON", e);
            return new DomainDetectionResult(
                BusinessDomain.OTHER, Collections.emptyMap(), "ERROR", Collections.emptySet());
        }
    }

    /**
     * Analyzes JSON schema to extract field names and structure.
     */
    private JsonSchemaAnalysis analyzeSchema(JsonNode root) {
        JsonSchemaAnalysis analysis = new JsonSchemaAnalysis();
        Set<String> allFieldNames = new HashSet<>();
        
        extractFieldNames(root, "", allFieldNames);
        analysis.setFieldNames(allFieldNames);
        analysis.setRootType(determineRootType(root));
        
        return analysis;
    }

    /**
     * Recursively extracts all field names from JSON structure.
     */
    private void extractFieldNames(JsonNode node, String prefix, Set<String> fieldNames) {
        if (node.isObject()) {
            java.util.Iterator<java.util.Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                java.util.Map.Entry<String, JsonNode> entry = fields.next();
                String fieldName = entry.getKey();
                JsonNode childNode = entry.getValue();
                String fullPath = prefix.isEmpty() ? fieldName : prefix + "." + fieldName;
                fieldNames.add(fullPath.toLowerCase());
                extractFieldNames(childNode, fullPath, fieldNames);
            }
        } else if (node.isArray() && node.size() > 0) {
            // Analyze first element of array
            extractFieldNames(node.get(0), prefix, fieldNames);
        }
    }

    /**
     * Determines if root is an object or array.
     */
    private String determineRootType(JsonNode root) {
        return root.isArray() ? "ARRAY" : "OBJECT";
    }

    /**
     * Computes scores for ALL supported domains in a single pass.
     * Adding a new domain: add scoreNewDomain() method and register it here.
     */
    private Map<BusinessDomain, Double> computeAllScores(JsonSchemaAnalysis schema) {
        Map<BusinessDomain, Double> scores = new LinkedHashMap<>();
        scores.put(BusinessDomain.ROOM_RESERVATION, scoreRoomReservation(schema));
        scores.put(BusinessDomain.SPA_RESERVATION,  scoreSpa(schema));
        scores.put(BusinessDomain.FOLIO,            scoreFolio(schema));
        scores.put(BusinessDomain.GOLF_RESERVATION,             scoreGolf(schema));
        scores.put(BusinessDomain.RESTAURANT,       scoreRestaurant(schema));
        scores.put(BusinessDomain.ACTIVITY,         0.0);
        scores.put(BusinessDomain.OTHER,            0.0);
        return scores;
    }

    /**
     * Returns the subset of exclusiveKeys that are found (as substring) in fieldNames.
     * An empty result means none matched — not this domain.
     */
    private Set<String> findMatchedExclusiveFields(Set<String> fieldNames, String... exclusiveKeys) {
        Set<String> matched = new HashSet<>();
        for (String key : exclusiveKeys) {
            String lowerKey = key.toLowerCase();
            for (String fieldName : fieldNames) {
                if (fieldName.contains(lowerKey)) {
                    matched.add(key);
                    break;
                }
            }
        }
        return matched;
    }

    /**
     * Scores how likely the JSON is a Room Reservation based on field names.
     */
    private double scoreRoomReservation(JsonSchemaAnalysis schema) {
        double score = 0.0;
        Set<String> fieldNames = schema.getFieldNames();

        // Strong exclusive indicators — NOT present in SPA or Folio
        if (containsAny(fieldNames, "checkin", "checkout", "check_in", "check_out", "arrival", "departure")) score += 0.5;
        if (containsAny(fieldNames, "resno", "subno", "restype", "internalrestype")) score += 0.4;
        if (containsAny(fieldNames, "noofrooms", "roomno", "room_number", "roomstay", "room_stays")) score += 0.3;
        if (containsAny(fieldNames, "ratecategory", "ratesegment", "marketsegment")) score += 0.2;

        // Generic indicators (down-weighted — also appear in SPA JSON)
        if (containsAny(fieldNames, "reservation", "booking")) score += 0.1;
        if (containsAny(fieldNames, "room", "roomtype")) score += 0.05;
        if (containsAny(fieldNames, "guest", "person", "customer")) score += 0.05;
        if (containsAny(fieldNames, "rate", "price")) score += 0.05;
        if (containsAny(fieldNames, "channel", "source", "market")) score += 0.05;

        return Math.min(score, 1.0);
    }

    /**
     * Scores how likely the JSON is SPA reservation based on field names.
     */
    private double scoreSpa(JsonSchemaAnalysis schema) {
        double score = 0.0;
        Set<String> fieldNames = schema.getFieldNames();
        
        // Strong indicators for SPA reservation
        if (containsAny(fieldNames, "spa_name", "spa_revenue", "spa_treatment_booked")) score += 0.5;
        if (containsAny(fieldNames, "spa", "treatment", "spatreatment")) score += 0.4;
        if (containsAny(fieldNames, "therapist", "staff", "provider")) score += 0.3;
        if (containsAny(fieldNames, "no_of_spa_guests", "numberofadults")) score += 0.3;
        if (containsAny(fieldNames, "reservation_start_time", "reservation_end_time")) score += 0.3;
        if (containsAny(fieldNames, "treatment_location", "location", "facility")) score += 0.2;
        if (containsAny(fieldNames, "appointment", "booking", "reservation")) score += 0.2;
        if (containsAny(fieldNames, "service_type", "treatment_type")) score += 0.2;
        
        return Math.min(score, 1.0);
    }

    /**
     * Scores how likely the JSON is FOLIO based on field names.
     */
    private double scoreFolio(JsonSchemaAnalysis schema) {
        double score = 0.0;
        Set<String> fieldNames = schema.getFieldNames();
        
        // Strong indicators for FOLIO
        if (containsAny(fieldNames, "folio", "account", "guest_account")) score += 0.4;
        if (containsAny(fieldNames, "charge", "debit", "credit")) score += 0.3;
        if (containsAny(fieldNames, "balance", "payment", "settlement")) score += 0.3;
        if (containsAny(fieldNames, "posting", "transaction", "entry")) score += 0.2;
        if (containsAny(fieldNames, "room", "stay", "reservation")) score += 0.1;
        
        return Math.min(score, 1.0);
    }

    /**
     * Scores how likely the JSON is a GOLF reservation.
     * Add more exclusive golf keywords here as new vendors are integrated.
     */
    private double scoreGolf(JsonSchemaAnalysis schema) {
        double score = 0.0;
        Set<String> fieldNames = schema.getFieldNames();
        // Generic golf vocabulary
        if (containsAny(fieldNames, "tee_time", "golf_course", "tee")) score += 0.5;
        if (containsAny(fieldNames, "handicap", "round")) score += 0.3;
        if (containsAny(fieldNames, "green_fee", "caddy", "fairway")) score += 0.3;
        // HART Golf exclusive fields
        if (containsAny(fieldNames, "course_starting_area")) score += 0.5;
        if (containsAny(fieldNames, "number_of_holes")) score += 0.4;
        if (containsAny(fieldNames, "course_name")) score += 0.3;
        if (containsAny(fieldNames, "reservation_date_time")) score += 0.3;
        if (containsAny(fieldNames, "number_of_players", "golfer", "player")) score += 0.2;
        if (containsAny(fieldNames, "reservation", "booking")) score += 0.05;
        return Math.min(score, 1.0);
    }

    /**
     * Scores how likely the JSON is a RESTAURANT reservation.
     * Add more exclusive restaurant keywords here as new vendors are integrated.
     */
    private double scoreRestaurant(JsonSchemaAnalysis schema) {
        double score = 0.0;
        Set<String> fieldNames = schema.getFieldNames();
        if (containsAny(fieldNames, "table_number", "covers", "seating")) score += 0.5;
        if (containsAny(fieldNames, "menu_item", "meal_type", "dining")) score += 0.4;
        if (containsAny(fieldNames, "restaurant", "outlet", "food_and_beverage")) score += 0.3;
        if (containsAny(fieldNames, "waiter", "server", "order")) score += 0.2;
        if (containsAny(fieldNames, "reservation", "booking")) score += 0.05;
        return Math.min(score, 1.0);
    }

    /**
     * Checks if any of the keywords exist in the field names.
     */
    private boolean containsAny(Set<String> fieldNames, String... keywords) {
        for (String keyword : keywords) {
            for (String fieldName : fieldNames) {
                if (fieldName.contains(keyword.toLowerCase())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Business domain enumeration.
     * To add a new domain:
     *   1. Add enum value here
     *   2. Add scoreNewDomain() method
     *   3. Register in computeAllScores()
     *   4. Add exclusive fields to findMatchedExclusiveFields block in detectDomain()
     *   5. Add generic-xslt/new-domain/ resource folder with template files
     */
    public enum BusinessDomain {
        ROOM_RESERVATION,
        SPA_RESERVATION,
        GOLF_RESERVATION,        // exclusive fields: course_starting_area, number_of_holes, course_name, tee_time, golf_course, handicap, green_fee
        RESTAURANT,  // future — exclusive fields: table_number, covers, menu_item
        FOLIO,
        ACTIVITY,    // future
        OTHER
    }

    /**
     * Rich result of domain detection.
     * Contains the detected domain, all domain scores, the method used
     * (EXCLUSIVE_FIELD or SCORING), and which exclusive fields triggered the match.
     * Consumed by XsltAdaptationService for mismatch detection and reporting.
     */
    @Getter
    @AllArgsConstructor
    public static class DomainDetectionResult {
        private final BusinessDomain domain;
        private final Map<BusinessDomain, Double> scores;
        private final String detectionMethod;        // "EXCLUSIVE_FIELD" | "SCORING" | "ERROR"
        private final Set<String> matchedExclusiveFields;

        public String buildScoreSummary() {
            if (scores.isEmpty()) return "  No scores available";
            return scores.entrySet().stream()
                .filter(e -> e.getValue() > 0.0)
                .sorted(Map.Entry.<BusinessDomain, Double>comparingByValue().reversed())
                .map(e -> String.format("  %-22s → %.2f%s",
                    e.getKey(), e.getValue(),
                    e.getKey() == domain ? "  ← detected" : ""))
                .collect(Collectors.joining("\n"));
        }
    }
}

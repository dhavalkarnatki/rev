package com.pms.selfservice.integration.ai.xslt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Utility for fuzzy field name matching using similarity algorithms.
 * Helps AI find correct field mappings when exact names don't match.
 */
@Component
public class SimilarityMatcher {
    private static final Logger log = LoggerFactory.getLogger(SimilarityMatcher.class);
    
    // Common field name variations and their canonical forms
    private static final Map<String, String> FIELD_ALIASES = new HashMap<>();
    
    static {
        // ID fields
        FIELD_ALIASES.put("reservationID", "reservationId");
        FIELD_ALIASES.put("reservation_id", "reservationId");
        FIELD_ALIASES.put("ReservationID", "reservationId");
        FIELD_ALIASES.put("guestID", "guestId");
        FIELD_ALIASES.put("guest_id", "guestId");
        FIELD_ALIASES.put("GuestID", "guestId");
        FIELD_ALIASES.put("roomingListID", "roomingListId");
        FIELD_ALIASES.put("rooming_list_id", "roomingListId");
        
        // Date fields
        FIELD_ALIASES.put("arrivalDate", "checkInDate");
        FIELD_ALIASES.put("arrival_date", "checkInDate");
        FIELD_ALIASES.put("ArrivalDate", "checkInDate");
        FIELD_ALIASES.put("departureDate", "checkOutDate");
        FIELD_ALIASES.put("departure_date", "checkOutDate");
        FIELD_ALIASES.put("DepartureDate", "checkOutDate");
        
        // Status fields
        FIELD_ALIASES.put("reservationStatus", "status");
        FIELD_ALIASES.put("reservation_status", "status");
        FIELD_ALIASES.put("ReservationStatus", "status");
        
        // Name fields
        FIELD_ALIASES.put("guestName", "firstName");
        FIELD_ALIASES.put("guest_name", "firstName");
        FIELD_ALIASES.put("GuestName", "firstName");
        FIELD_ALIASES.put("guestLastName", "lastName");
        FIELD_ALIASES.put("guest_last_name", "lastName");
        FIELD_ALIASES.put("GuestLastName", "lastName");
        
        // Confirmation fields
        FIELD_ALIASES.put("confirmationNo", "confirmationCode");
        FIELD_ALIASES.put("confirmation_no", "confirmationCode");
        FIELD_ALIASES.put("ConfirmationNo", "confirmationCode");
        
        // Contact fields
        FIELD_ALIASES.put("telephoneNo", "phoneNumber");
        FIELD_ALIASES.put("telephone_no", "phoneNumber");
        FIELD_ALIASES.put("TelephoneNo", "phoneNumber");
        FIELD_ALIASES.put("mobileNo", "mobileNumber");
        FIELD_ALIASES.put("mobile_no", "mobileNumber");
        FIELD_ALIASES.put("MobileNo", "mobileNumber");
    }

    /**
     * Finds the best matching field name from a list of candidates using similarity algorithms.
     * 
     * @param targetField The field name to match
     * @param candidates List of candidate field names
     * @return Best matching field name or null if no good match found
     */
    public String findBestMatch(String targetField, java.util.List<String> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        
        // Check exact match (case-insensitive)
        for (String candidate : candidates) {
            if (candidate.equalsIgnoreCase(targetField)) {
                return candidate;
            }
        }
        
        // Check alias mapping
        String canonicalTarget = FIELD_ALIASES.getOrDefault(targetField, targetField);
        for (String candidate : candidates) {
            String canonicalCandidate = FIELD_ALIASES.getOrDefault(candidate, candidate);
            if (canonicalCandidate.equalsIgnoreCase(canonicalTarget)) {
                return candidate;
            }
        }
        
        // Use Levenshtein distance for fuzzy matching
        String bestMatch = null;
        double bestScore = 0.0;
        
        for (String candidate : candidates) {
            double score = calculateSimilarity(targetField, candidate);
            if (score > bestScore && score > 0.6) { // Threshold for good match
                bestScore = score;
                bestMatch = candidate;
            }
        }
        
        if (bestMatch != null) {
            log.debug("Found similar match: '{}' -> '{}' (score: {})", targetField, bestMatch, bestScore);
        }
        
        return bestMatch;
    }

    /**
     * Calculates similarity between two strings using Levenshtein distance.
     * Returns a value between 0.0 (no similarity) and 1.0 (exact match).
     */
    private double calculateSimilarity(String s1, String s2) {
        if (s1 == null || s2 == null) {
            return 0.0;
        }
        
        if (s1.equals(s2)) {
            return 1.0;
        }
        
        int maxLength = Math.max(s1.length(), s2.length());
        if (maxLength == 0) {
            return 1.0;
        }
        
        int distance = levenshteinDistance(s1.toLowerCase(), s2.toLowerCase());
        return 1.0 - ((double) distance / maxLength);
    }

    /**
     * Calculates Levenshtein distance between two strings.
     */
    private int levenshteinDistance(String s1, String s2) {
        int[][] dp = new int[s1.length() + 1][s2.length() + 1];
        
        for (int i = 0; i <= s1.length(); i++) {
            dp[i][0] = i;
        }
        
        for (int j = 0; j <= s2.length(); j++) {
            dp[0][j] = j;
        }
        
        for (int i = 1; i <= s1.length(); i++) {
            for (int j = 1; j <= s2.length(); j++) {
                int cost = s1.charAt(i - 1) == s2.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(
                    Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                );
            }
        }
        
        return dp[s1.length()][s2.length()];
    }

    /**
     * Normalizes field name by removing common prefixes/suffixes and converting to camelCase.
     */
    public String normalizeFieldName(String fieldName) {
        if (fieldName == null || fieldName.isEmpty()) {
            return fieldName;
        }
        
        // Remove common prefixes
        String normalized = fieldName.replaceAll("^(reservation|guest|roomingList|booking)", "");
        
        // Convert to camelCase
        normalized = toCamelCase(normalized);
        
        return normalized;
    }

    /**
     * Converts string to camelCase.
     */
    private String toCamelCase(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        
        StringBuilder result = new StringBuilder();
        boolean capitalizeNext = false;
        
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '_' || c == '-' || c == ' ') {
                capitalizeNext = true;
            } else if (capitalizeNext) {
                result.append(Character.toUpperCase(c));
                capitalizeNext = false;
            } else {
                result.append(Character.toLowerCase(c));
            }
        }
        
        return result.toString();
    }
}

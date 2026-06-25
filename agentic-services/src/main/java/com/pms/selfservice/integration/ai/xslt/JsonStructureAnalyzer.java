package com.pms.selfservice.integration.ai.xslt;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes JSON structure to determine correct XPath for main loop in XSLT.
 * This is a generic solution that works for any JSON structure, not PMS-specific.
 */
@Slf4j
@Component
public class JsonStructureAnalyzer {

    private final ObjectMapper objectMapper;

    public JsonStructureAnalyzer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Analyzes JSON structure and returns the correct XPath for the main loop.
     * 
     * @param rawJson The raw JSON string to analyze
     * @return The correct XPath expression for iterating over the main array
     */
    public String determineMainLoopXPath(String rawJson) {
        try {
            JsonNode rootNode = objectMapper.readTree(rawJson);
            
            if (rootNode.isArray()) {
                // Root array: [{...}, {...}]
                // Saxon json-to-xml() produces: document → <fn:array> → <fn:map>...
                // The root element IS fn:array, NOT wrapped in fn:map
                log.info("Detected root array structure");
                return "$resultXML/fn:array/fn:map";
            } else if (rootNode.isObject()) {
                // Root object: search recursively (up to 3 levels) for the entity array
                String arrayPath = findReservationArrayPath(rootNode, 3);
                if (arrayPath != null) {
                    // Build XPath: "data.reservations" → $resultXML/fn:map/fn:map[@key='data']/fn:array[@key='reservations']/fn:map
                    String[] parts = arrayPath.split("\\.");
                    StringBuilder xpath = new StringBuilder("$resultXML/fn:map");
                    for (int i = 0; i < parts.length - 1; i++) {
                        xpath.append("/fn:map[@key='").append(parts[i]).append("']");
                    }
                    xpath.append("/fn:array[@key='").append(parts[parts.length - 1]).append("']/fn:map");
                    log.info("Detected root object with reservation array at path '{}'", arrayPath);
                    return xpath.toString();
                } else {
                    // No array found — try to locate a deeply nested single reservation OBJECT
                    // e.g. {"AUTOTASK": {"RESERVATION": {...}}} → AUTOTASK.RESERVATION
                    String objectPath = findReservationObjectPath(rootNode, 4);
                    if (objectPath != null) {
                        String[] parts = objectPath.split("\\.");
                        StringBuilder xpath = new StringBuilder("$resultXML/fn:map");
                        for (String part : parts) {
                            xpath.append("/fn:map[@key='").append(part).append("']");
                        }
                        log.info("Detected deeply nested single reservation object at path '{}'", objectPath);
                        return xpath.toString();
                    }
                    // True single root-level reservation object
                    log.info("Detected root object without array - treating as single reservation");
                    return "$resultXML/fn:map";
                }
            } else {
                log.warn("Unknown JSON structure type, using default path");
                return "$resultXML/fn:map";
            }
        } catch (Exception e) {
            log.error("Failed to analyze JSON structure, using default path", e);
            return "$resultXML/fn:map";
        }
    }

    /**
     * Searches recursively (up to maxDepth) for the most likely entity/reservation array.
     * Scores each candidate array by key name and element richness, returns the best match
     * as a dot-notation path (e.g. "data.reservations").
     *
     * @param node     Root JSON object to search
     * @param maxDepth Maximum nesting depth to search
     * @return Dot-notation path to best array, or null if none found
     */
    private String findReservationArrayPath(JsonNode node, int maxDepth) {
        if (node == null || !node.isObject()) return null;
        List<String[]> candidates = new ArrayList<>();
        collectArrayCandidates(node, "", 0, maxDepth, candidates);
        if (candidates.isEmpty()) return null;
        candidates.sort((a, b) -> Integer.compare(Integer.parseInt(b[1]), Integer.parseInt(a[1])));
        String best = candidates.get(0)[0];
        log.info("Reservation array candidates (top): path='{}' score={}", best, candidates.get(0)[1]);
        return best;
    }

    private void collectArrayCandidates(JsonNode node, String path, int depth, int maxDepth,
                                        List<String[]> candidates) {
        if (depth > maxDepth || !node.isObject()) return;
        var fields = node.fields();
        while (fields.hasNext()) {
            var entry = fields.next();
            String key   = entry.getKey();
            JsonNode val = entry.getValue();
            String child = path.isEmpty() ? key : path + "." + key;
            if (val.isArray() && val.size() > 0 && val.get(0).isObject()) {
                candidates.add(new String[]{child, String.valueOf(scoreEntityArray(key, val))});
            } else if (val.isObject()) {
                collectArrayCandidates(val, child, depth + 1, maxDepth, candidates);
            }
        }
    }

    /**
     * When no entity arrays are found, searches for the deepest nested OBJECT whose key name
     * matches reservation-like keywords (e.g. RESERVATION, BOOKING, STAY).
     * Used for PMS systems like SIHOT where the payload is a single deeply nested object.
     *
     * @param node     Root JSON object
     * @param maxDepth Maximum nesting depth to search
     * @return Dot-notation path (e.g. "AUTOTASK.RESERVATION"), or null if none found
     */
    private String findReservationObjectPath(JsonNode node, int maxDepth) {
        if (node == null || !node.isObject()) return null;
        List<String[]> candidates = new ArrayList<>();
        collectObjectCandidates(node, "", 0, maxDepth, candidates);
        if (candidates.isEmpty()) return null;
        candidates.sort((a, b) -> Integer.compare(Integer.parseInt(b[1]), Integer.parseInt(a[1])));
        String best = candidates.get(0)[0];
        log.info("Reservation object path (top): path='{}' score={}", best, candidates.get(0)[1]);
        return best;
    }

    private void collectObjectCandidates(JsonNode node, String path, int depth, int maxDepth,
                                         List<String[]> candidates) {
        if (depth > maxDepth || !node.isObject()) return;
        var fields = node.fields();
        while (fields.hasNext()) {
            var entry = fields.next();
            String key   = entry.getKey();
            JsonNode val = entry.getValue();
            String child = path.isEmpty() ? key : path + "." + key;
            if (val.isObject()) {
                int score = scoreReservationObject(key, val);
                if (score > 0) {
                    candidates.add(new String[]{child, String.valueOf(score)});
                }
                // Always recurse deeper regardless of score
                collectObjectCandidates(val, child, depth + 1, maxDepth, candidates);
            }
        }
    }

    private int scoreReservationObject(String key, JsonNode node) {
        int score = 0;
        String upperKey = key.toUpperCase();
        // Exact or partial match on reservation keywords (case-insensitive)
        List<String> exactKeywords = Arrays.asList(
            "RESERVATION", "BOOKING", "STAY", "ROOMRESERVATION", "ROOM_RESERVATION"
        );
        List<String> partialKeywords = Arrays.asList(
            "RESERV", "BOOK"
        );
        for (String kw : exactKeywords) {
            if (upperKey.equals(kw)) { score += 5; break; }
        }
        if (score == 0) {
            for (String kw : partialKeywords) {
                if (upperKey.contains(kw)) { score += 3; break; }
            }
        }
        if (score == 0) return 0; // Key name must match — don't accept random objects
        // Richer objects are more likely to be the entity
        if (node.size() >= 10) score += 2;
        if (node.size() >= 20) score += 2;
        // Bonus if it contains date/guest/room-like field names
        List<String> resTerms = Arrays.asList(
            "arrival", "departure", "checkin", "checkout", "resno", "resnumber",
            "arrive", "depart", "status", "hotel"
        );
        var it = node.fieldNames();
        while (it.hasNext()) {
            String fn = it.next().toLowerCase();
            for (String t : resTerms) { if (fn.contains(t)) { score += 1; break; } }
        }
        return score;
    }

    private int scoreEntityArray(String key, JsonNode array) {
        int score = 1;
        String lk = key.toLowerCase();
        List<String> highValue = Arrays.asList(
            "reservation", "reservations", "booking", "bookings", "stay", "stays",
            "room", "rooms", "spa", "spareservation", "spareservations", "treatment", "treatments",
            "appointment", "appointments", "items", "records", "results", "data", "list", "entries"
        );
        for (String kw : highValue) {
            if (lk.equals(kw)) { score += 5; break; }
            if (lk.contains(kw)) { score += 3; break; }
        }
        JsonNode first = array.get(0);
        int fieldCount = first.size();
        if (fieldCount >= 5)  score += 2;
        if (fieldCount >= 10) score += 2;
        List<String> resTerms = Arrays.asList(
            "id", "status", "date", "arrival", "departure", "checkin", "checkout",
            "check", "room", "guest", "reservation", "booking", "rate", "price",
            "spa", "treatment", "appointment", "profile", "revenue"
        );
        var it = first.fieldNames();
        while (it.hasNext()) {
            String fn = it.next().toLowerCase();
            for (String t : resTerms) { if (fn.contains(t)) { score++; break; } }
        }
        return score;
    }

    /**
     * Inserts the for-each loop programmatically based on JSON structure analysis.
     * This is the foolproof approach that doesn't depend on AI for the main loop.
     * 
     * @param xslt The XSLT containing the PROGRAMMATIC_LOOP_INSERTION_POINT comment
     * @param rawJson The raw JSON to analyze
     * @return The XSLT with the for-each loop inserted
     */
    public String insertForEachLoop(String xslt, String rawJson) {
        String xpath = determineMainLoopXPath(rawJson);
        log.info("Inserting for-each loop with XPath: {}", xpath);
        
        // Step 1: Remove any existing for-each loops that AI might have added inside the output array
        xslt = xslt.replaceAll(
            "(?s)<xsl:for-each[^>]*>\\s*<xsl:call-template name=\"reservationMessage\">\\s*<xsl:with-param name=\"reservationData\" select=\"\\.\"\\s*/>\\s*</xsl:call-template>\\s*</xsl:for-each>",
            ""
        );
        
        String forEachLoop = "                <xsl:for-each select=\"" + xpath + "\">\n" +
                             "                    <xsl:call-template name=\"reservationMessage\">\n" +
                             "                        <xsl:with-param name=\"reservationData\" select=\".\"/>\n" +
                             "                    </xsl:call-template>\n" +
                             "                </xsl:for-each>";
        
        // Step 2: Try primary insertion point (comment placed by us in generic template)
        if (xslt.contains("<!-- PROGRAMMATIC_LOOP_INSERTION_POINT -->")) {
            log.info("Inserting loop at PROGRAMMATIC_LOOP_INSERTION_POINT");
            return xslt.replace("<!-- PROGRAMMATIC_LOOP_INSERTION_POINT -->", forEachLoop);
        }
        
        // Step 2.5: Guard — some domains (e.g. Golf) have AI generate a complete for-each where
        // $reservationData is a local xsl:variable rather than an xsl:param on reservationMessage.
        // After Step 1 removed the bad call-template for-each, that good for-each is still present.
        // If we fall through to Step 3 here we would re-inject the broken recursive pattern.
        // Detect this by checking whether a proper content-bearing for-each already exists.
        if (xslt.contains("<xsl:for-each") && xslt.contains("<xsl:variable name=\"reservationData\"")) {
            log.info("XSLT already contains a complete for-each with local reservationData variable — skipping fallback insertion");
            return xslt;
        }

        // Step 3: Fallback — AI removed the comment; insert inside the <array> in the main template
        // Find the <array xmlns="..."> that wraps the output and inject the loop
        log.warn("PROGRAMMATIC_LOOP_INSERTION_POINT not found — using fallback array insertion");
        String arrayOpenTag = "<array xmlns=\"http://www.w3.org/2005/xpath-functions\">";
        int arrayIdx = xslt.indexOf(arrayOpenTag);
        if (arrayIdx != -1) {
            int insertIdx = arrayIdx + arrayOpenTag.length();
            xslt = xslt.substring(0, insertIdx) + "\n" + forEachLoop + xslt.substring(insertIdx);
            log.info("Fallback insertion successful inside <array> element");
        } else {
            log.error("Could not find insertion point for for-each loop — XSLT may produce no output");
        }
        return xslt;
    }
    
    /**
     * Fixes common AI errors in generated XSLT.
     * This includes regex pattern errors and other common mistakes.
     * 
     * @param xslt The generated XSLT that may contain AI errors
     * @return The XSLT with common errors fixed
     */
    public String fixCommonAiErrors(String xslt) {
        log.info("Fixing common AI errors in generated XSLT");
        
        // Fix 1: Regex pattern errors: (d{2}) -> (\d{2}), (d{4}) -> (\d{4})
        xslt = xslt.replaceAll("\\(d\\{2\\}\\)", "(\\\\d{2})");
        xslt = xslt.replaceAll("\\(d\\{4\\}\\)", "(\\\\d{4})");
        
        // Fix 2: Namespace typo
        xslt = xslt.replaceAll("http://www\\.w3\\.2005/xpath-functions", "http://www.w3.org/2005/xpath-functions");
        
        // Fix 3: Duration calculation - AI uses '/ xs:dayTimeDuration(...)' but '/' is path separator in XPath, not division
        // Replace pattern: (xs:date(A) - xs:date(B)) / xs:dayTimeDuration('P1D')
        // With correct:    days-from-duration(xs:date(A) - xs:date(B))
        xslt = xslt.replaceAll(
            "\\(\\s*(xs:date\\([^)]+\\))\\s*-\\s*(xs:date\\([^)]+\\))\\s*\\)\\s*/\\s*xs:dayTimeDuration\\('[^']*'\\)",
            "days-from-duration($1 - $2)"
        );
        // Also handle: xs:date(A) - xs:date(B) with 'div xs:dayTimeDuration' (already correct but normalize)
        xslt = xslt.replaceAll(
            "\\(\\s*(xs:date\\([^)]+\\))\\s*-\\s*(xs:date\\([^)]+\\))\\s*\\)\\s*div\\s*xs:dayTimeDuration\\('[^']*'\\)",
            "days-from-duration($1 - $2)"
        );
        
        // Fix 4: Remove duplicate formatToISO8601 template that AI generates
        // The template is already defined in generic-template.xml; AI must not re-define it
        xslt = removeDuplicateTemplate(xslt, "formatToISO8601");

        // Fix 5: Replace empty for-each selectors select="''" with empty sequence select="()"
        // select="''" iterates once over an empty string → spurious blank entries in output arrays
        xslt = xslt.replace("select=\"''\"", "select=\"()\"");

        // Fix 6: sum(...) != '' → sum(...) != 0
        // sum() always returns xs:double; comparing xs:double to xs:string '' is XPTY0004 in
        // XSLT 3.0 strict mode (Saxon). The intent is "non-zero sum", so replace with numeric 0.
        // Pattern: sum(<xpath-expr>) != ''  (no nested parens in typical xpath sum arguments)
        xslt = xslt.replaceAll("\\bsum\\(([^)]+)\\)\\s*!=\\s*''", "sum($1) != 0");

        log.info("Common AI errors fixed");
        return xslt;
    }

    /**
     * Fixes field type mismatches where the AI uses fn:string for numeric/boolean JSON fields.
     * Analyzes the actual JSON structure to determine the correct XPath type for every field key,
     * then replaces incorrect fn:string[@key='X'] references with fn:number or fn:boolean.
     *
     * @param xslt    The XSLT string to fix
     * @param rawJson The raw JSON used to determine actual field types
     * @return XSLT with corrected field type expressions
     */
    public String fixFieldTypeMismatches(String xslt, String rawJson) {
        try {
            JsonNode rootNode = objectMapper.readTree(rawJson);
            Set<String> numericKeys  = new HashSet<>();
            Set<String> booleanKeys  = new HashSet<>();
            Set<String> seenAsArray  = new HashSet<>();
            Set<String> seenAsObject = new HashSet<>();
            collectFieldTypes(rootNode, numericKeys, booleanKeys);
            collectArrayAndMixedKeys(rootNode, seenAsArray, seenAsObject);

            int fixCount = 0;

            // Fix 1: fn:string used for numeric fields
            for (String key : numericKeys) {
                String wrong   = "fn:string[@key='" + key + "']";
                String correct = "fn:number[@key='" + key + "']";
                if (xslt.contains(wrong)) {
                    xslt = xslt.replace(wrong, correct);
                    fixCount++;
                    log.info("Fixed type mismatch: fn:string → fn:number for key '{}'", key);
                }
            }

            // Fix 2: fn:string used for boolean fields
            for (String key : booleanKeys) {
                String wrong   = "fn:string[@key='" + key + "']";
                String correct = "fn:boolean[@key='" + key + "']";
                if (xslt.contains(wrong)) {
                    xslt = xslt.replace(wrong, correct);
                    fixCount++;
                    log.info("Fixed type mismatch: fn:string → fn:boolean for key '{}'", key);
                }
            }

            // Fix 3: fn:map used for array fields inside xsl:for-each selects
            // Keys that ALWAYS appear as arrays  → hard fix to fn:array[@key='X']/fn:map
            // Keys that appear as BOTH (mixed)   → union (fn:map[@key='X'] | fn:array[@key='X']/fn:map)
            for (String key : seenAsArray) {
                String wrongFnMap = "fn:map[@key='" + key + "']";
                if (seenAsObject.contains(key)) {
                    // Mixed: use union to handle both structures safely
                    String unionExpr = "(fn:map[@key='" + key + "'] | fn:array[@key='" + key + "']/fn:map)";
                    int before = xslt.length();
                    xslt = fixForEachArrayMismatch(xslt, wrongFnMap, unionExpr, key);
                    if (xslt.length() != before) fixCount++;
                } else {
                    // Always an array — straight replacement
                    String correctFnArray = "fn:array[@key='" + key + "']/fn:map";
                    int before = xslt.length();
                    xslt = fixForEachArrayMismatch(xslt, wrongFnMap, correctFnArray, key);
                    if (xslt.length() != before) fixCount++;
                }
            }

            if (fixCount > 0) {
                log.info("Fixed {} field type mismatches in XSLT", fixCount);
            } else {
                log.info("No field type mismatches found");
            }
            return xslt;
        } catch (Exception e) {
            log.error("Failed to fix field type mismatches — skipping", e);
            return xslt;
        }
    }

    /**
     * Recursively traverses a JSON node, collecting keys whose values are numeric or boolean.
     */
    private void collectFieldTypes(JsonNode node, Set<String> numericKeys, Set<String> booleanKeys) {
        if (node.isObject()) {
            node.fields().forEachRemaining(entry -> {
                JsonNode value = entry.getValue();
                if (value.isNumber()) {
                    numericKeys.add(entry.getKey());
                } else if (value.isBoolean()) {
                    booleanKeys.add(entry.getKey());
                }
                if (value.isContainerNode()) {
                    collectFieldTypes(value, numericKeys, booleanKeys);
                }
            });
        } else if (node.isArray()) {
            node.forEach(item -> collectFieldTypes(item, numericKeys, booleanKeys));
        }
    }

    /**
     * Recursively traverses a JSON node, collecting keys whose values are arrays
     * (seenAsArray) or objects (seenAsObject). Keys in both sets are "mixed" —
     * they sometimes appear as an array and sometimes as a single object.
     */
    private void collectArrayAndMixedKeys(JsonNode node, Set<String> seenAsArray, Set<String> seenAsObject) {
        if (node.isObject()) {
            node.fields().forEachRemaining(entry -> {
                JsonNode value = entry.getValue();
                if (value.isArray()) {
                    seenAsArray.add(entry.getKey());
                } else if (value.isObject()) {
                    seenAsObject.add(entry.getKey());
                }
                if (value.isContainerNode()) {
                    collectArrayAndMixedKeys(value, seenAsArray, seenAsObject);
                }
            });
        } else if (node.isArray()) {
            node.forEach(item -> collectArrayAndMixedKeys(item, seenAsArray, seenAsObject));
        }
    }

    /**
     * Replaces wrongFnMap with correctExpr ONLY inside &lt;xsl:for-each select="..."&gt;
     * opening tags. Leaves all other occurrences untouched (e.g. navigation paths).
     */
    private String fixForEachArrayMismatch(String xslt, String wrongFnMap, String correctExpr, String keyName) {
        if (!xslt.contains(wrongFnMap)) return xslt;
        StringBuilder result = new StringBuilder();
        int searchPos = 0;
        final String FOR_EACH_OPEN = "<xsl:for-each ";
        while (searchPos < xslt.length()) {
            int feStart = xslt.indexOf(FOR_EACH_OPEN, searchPos);
            if (feStart == -1) {
                result.append(xslt, searchPos, xslt.length());
                break;
            }
            // Append everything up to (and including) the for-each opening tag start
            result.append(xslt, searchPos, feStart);
            // Find the closing '>' of this for-each opening tag
            int feClose = xslt.indexOf('>', feStart);
            if (feClose == -1) {
                result.append(xslt, feStart, xslt.length());
                break;
            }
            String feTag = xslt.substring(feStart, feClose + 1);
            if (feTag.contains(wrongFnMap)) {
                String fixedTag = feTag.replace(wrongFnMap, correctExpr);
                result.append(fixedTag);
                log.info("Fixed for-each array mismatch: key='{}' {} \u2192 {}", keyName, wrongFnMap, correctExpr);
            } else {
                result.append(feTag);
            }
            searchPos = feClose + 1;
        }
        return result.toString();
    }

    /**
     * Detects JSON fields whose values are time-only (HH:MM or HH:MM:SS format) and
     * rewrites any fcn:get8601DateTimeZone(...) calls that wrap those fields so they
     * combine the date part from a full ISO datetime field with the time field,
     * producing a valid ISO 8601 datetime.
     *
     * <p>Problem: AI generates {@code fcn:get8601DateTimeZone(concat(timeField, ':00.0T0Z'))}
     * but fcn:get8601DateTimeZone requires a complete YYYY-MM-DDTHH:MM:SS string.
     * Fix: {@code fcn:get8601DateTimeZone(concat(substring(isoDateField, 1, 10), 'T', timeField, ':00.000'))}
     *
     * @param xslt    The generated XSLT string
     * @param rawJson The source JSON used to detect time-only fields and find a date source
     * @return XSLT with time-only datetime calls corrected
     */
    public String fixTimeOnlyDatetimeConcat(String xslt, String rawJson) {
        try {
            JsonNode rootNode = objectMapper.readTree(rawJson);
            JsonNode sample = rootNode.isArray() ? rootNode.get(0) : rootNode;
            if (sample == null || !sample.isObject()) return xslt;

            Set<String> timeOnlyFields = new HashSet<>();
            String isoDateField = null;

            Iterator<Map.Entry<String, JsonNode>> fields = sample.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                if (!entry.getValue().isTextual()) continue;
                String val = entry.getValue().asText().trim();
                if (val.matches("^\\d{1,2}:\\d{2}(:\\d{2})?$")) {
                    timeOnlyFields.add(entry.getKey());
                    log.debug("Detected time-only field: '{}' = '{}'", entry.getKey(), val);
                } else if (isoDateField == null && val.matches("^\\d{4}-\\d{2}-\\d{2}T.*")) {
                    isoDateField = entry.getKey();
                }
            }

            if (timeOnlyFields.isEmpty() || isoDateField == null) return xslt;
            log.info("fixTimeOnlyDatetimeConcat: time-only fields={}, date source='{}'", timeOnlyFields, isoDateField);

            int fixCount = 0;
            for (String timeField : timeOnlyFields) {
                String escapedKey = Pattern.quote(timeField);

                // Pattern A: fcn:get8601DateTimeZone(concat($X/fn:string[@key='TIME'], 'ANY_SUFFIX'))
                Pattern patA = Pattern.compile(
                    "fcn:get8601DateTimeZone\\(concat\\(" +
                    "([\\$\\w]+/fn:string\\[@key='" + escapedKey + "'\\])" +
                    "\\s*,\\s*'[^']*'\\)\\)");
                Matcher mA = patA.matcher(xslt);
                if (mA.find()) {
                    String ctxPath = mA.group(1);
                    String varPrefix = ctxPath.substring(0, ctxPath.indexOf("/fn:string"));
                    String fix = "fcn:get8601DateTimeZone(concat(substring(" + varPrefix +
                        "/fn:string[@key='" + isoDateField + "'], 1, 10), 'T', " +
                        varPrefix + "/fn:string[@key='" + timeField + "'], ':00.000'))";
                    xslt = mA.replaceAll(Matcher.quoteReplacement(fix));
                    log.info("Fixed time-only concat (pattern A) for field '{}' using date source '{}'", timeField, isoDateField);
                    fixCount++;
                }

                // Pattern B: fcn:get8601DateTimeZone($X/fn:string[@key='TIME'])  (no concat)
                Pattern patB = Pattern.compile(
                    "fcn:get8601DateTimeZone\\(" +
                    "([\\$\\w]+/fn:string\\[@key='" + escapedKey + "'\\])" +
                    "\\)");
                Matcher mB = patB.matcher(xslt);
                if (mB.find()) {
                    String ctxPath = mB.group(1);
                    String varPrefix = ctxPath.substring(0, ctxPath.indexOf("/fn:string"));
                    String fix = "fcn:get8601DateTimeZone(concat(substring(" + varPrefix +
                        "/fn:string[@key='" + isoDateField + "'], 1, 10), 'T', " +
                        varPrefix + "/fn:string[@key='" + timeField + "'], ':00.000'))";
                    xslt = mB.replaceAll(Matcher.quoteReplacement(fix));
                    log.info("Fixed time-only bare call (pattern B) for field '{}' using date source '{}'", timeField, isoDateField);
                    fixCount++;
                }
            }

            if (fixCount > 0) log.info("fixTimeOnlyDatetimeConcat: fixed {} occurrence(s)", fixCount);
            return xslt;
        } catch (Exception e) {
            log.error("fixTimeOnlyDatetimeConcat failed — skipping: {}", e.getMessage());
            return xslt;
        }
    }

    /**
     * Strips all {@code fcn:get8601DateTimeZone(EXPR)} calls, leaving only the inner {@code EXPR}.
     *
     * <p>The room-reservation domain forbids the {@code fcn:} extension namespace — the production
     * pipeline does not register it for that domain.  Any {@code fcn:} calls injected by the AI or
     * by {@link #fixTimeOnlyDatetimeConcat} must therefore be unwrapped so that the resulting
     * XPath expression (e.g. {@code concat(substring(...), 'T', ...)}) is used directly inside
     * the {@code formatToISO8601} named-template call.</p>
     *
     * <p>Uses balanced-parenthesis counting so nested expressions such as
     * {@code fcn:get8601DateTimeZone(concat(a, 'T', b, ':00.000'))} are handled correctly.</p>
     */
    public String stripFcnExtensionCalls(String xslt) {
        final String MARKER = "fcn:get8601DateTimeZone(";
        if (!xslt.contains(MARKER)) return xslt;

        StringBuilder result = new StringBuilder(xslt.length());
        int pos = 0;
        int fixCount = 0;

        while (pos < xslt.length()) {
            int idx = xslt.indexOf(MARKER, pos);
            if (idx < 0) {
                result.append(xslt, pos, xslt.length());
                break;
            }
            result.append(xslt, pos, idx);

            int argStart = idx + MARKER.length();
            int depth = 1;
            int i = argStart;
            while (i < xslt.length() && depth > 0) {
                char c = xslt.charAt(i++);
                if (c == '(') depth++;
                else if (c == ')') depth--;
            }
            result.append(xslt, argStart, i - 1);
            pos = i;
            fixCount++;
        }

        if (fixCount > 0) log.info("stripFcnExtensionCalls: removed {} fcn:get8601DateTimeZone wrapper(s)", fixCount);
        return result.toString();
    }

    /**
     * Detects and fixes the AI anti-pattern {@code fn:days-from-duration(xs:date(EXPR))} where
     * only a single date is passed instead of a duration (date subtraction).
     *
     * <p>Saxon (XPTY0004) rejects this at compile time because {@code fn:days-from-duration}
     * expects {@code xs:duration} but receives {@code xs:date}.  The correct form is
     * {@code fn:days-from-duration(xs:date(checkout) - xs:date(checkin))}.</p>
     *
     * <p>When a single-date call is detected the expression is replaced with the literal
     * {@code 0} so the stylesheet at least compiles.  A warning is logged so the developer
     * knows to regenerate the XSLT with an up-to-date generic template that has the correct
     * two-date {@code numberOfNights} formula.</p>
     */
    public String fixDaysFromDurationSingleDate(String xslt) {
        final String OUTER = "fn:days-from-duration(";
        if (!xslt.contains(OUTER)) return xslt;

        StringBuilder result = new StringBuilder(xslt.length());
        int pos = 0;
        int fixCount = 0;

        while (pos < xslt.length()) {
            int idx = xslt.indexOf(OUTER, pos);
            if (idx < 0) {
                result.append(xslt, pos, xslt.length());
                break;
            }

            int argStart = idx + OUTER.length();
            int depth = 1;
            int i = argStart;
            while (i < xslt.length() && depth > 0) {
                char c = xslt.charAt(i++);
                if (c == '(') depth++;
                else if (c == ')') depth--;
            }
            String inner = xslt.substring(argStart, i - 1).trim();

            boolean isSingleDate = inner.startsWith("xs:date(")
                && inner.indexOf("xs:date(", 1) < 0;

            if (isSingleDate) {
                result.append(xslt, pos, idx);
                result.append("0");
                pos = i;
                fixCount++;
                log.warn("fixDaysFromDurationSingleDate: replaced single-date fn:days-from-duration() with 0 " +
                         "— regenerate XSLT to get correct numberOfNights (checkout - checkin formula)");
            } else {
                result.append(xslt, pos, argStart);
                pos = argStart;
            }
        }

        if (fixCount > 0) log.info("fixDaysFromDurationSingleDate: fixed {} occurrence(s)", fixCount);
        return result.toString();
    }

    /**
     * Removes all but the first occurrence of a named xsl:template in the XSLT.
     * Used to eliminate duplicate templates generated by AI when the template
     * is already defined in the generic base template.
     *
     * @param xslt         The XSLT string
     * @param templateName The template name to deduplicate
     * @return XSLT with duplicate template removed
     */
    private String removeDuplicateTemplate(String xslt, String templateName) {
        // Use the full opening tag as marker so we match ONLY template definitions,
        // not <xsl:call-template name="X"> references which share the same name= attribute.
        String marker = "<xsl:template name=\"" + templateName + "\"";
        int firstIdx = xslt.indexOf(marker);
        if (firstIdx == -1) {
            return xslt; // template not defined at all
        }
        int secondIdx = xslt.indexOf(marker, firstIdx + marker.length());
        if (secondIdx == -1) {
            return xslt; // only one definition — nothing to remove
        }

        log.warn("Duplicate template '{}' detected in AI-generated XSLT — removing the AI copy", templateName);

        // secondIdx IS the start of the duplicate <xsl:template> tag — no need for lastIndexOf
        int templateStart = secondIdx;

        // Find the matching </xsl:template> closing tag after the duplicate definition
        String closingTag = "</xsl:template>";
        int templateEnd = xslt.indexOf(closingTag, secondIdx);
        if (templateEnd == -1) {
            return xslt;
        }
        templateEnd += closingTag.length();

        // Remove the duplicate block (second occurrence)
        xslt = xslt.substring(0, templateStart) + xslt.substring(templateEnd);
        log.info("Removed duplicate '{}' template from AI-generated XSLT", templateName);
        return xslt;
    }
}

package com.pms.selfservice.util;

import java.net.URI;
import java.util.regex.Pattern;

/**
 * Utility methods for masking sensitive data in logs and API responses.
 * Never let credentials, tokens, or keys appear in plain text.
 */
public final class MaskingUtils {

    private static final Pattern BEARER_PATTERN    = Pattern.compile("(?i)(Bearer\\s+)[^\\s\"']+");
    private static final Pattern API_KEY_PATTERN   = Pattern.compile("(?i)(api[_-]?key[\"'\\s:=]+)[^\\s\"'&]+");
    private static final Pattern PASSWORD_PATTERN  = Pattern.compile("(?i)(password[\"'\\s:=]+)[^\\s\"'&]+");
    private static final Pattern TOKEN_PATTERN     = Pattern.compile("(?i)(token[\"'\\s:=]+)[^\\s\"'&]+");
    private static final String  MASK              = "***REDACTED***";

    private MaskingUtils() {}

    /**
     * Masks credentials in a URL's query string (e.g. ?api_key=abc → ?api_key=***)
     */
    public static String maskUrl(String url) {
        if (url == null) return null;
        try {
            URI uri = new URI(url);
            String query = uri.getQuery();
            if (query == null) return url;
            String maskedQuery = API_KEY_PATTERN.matcher(query).replaceAll("$1" + MASK);
            maskedQuery = PASSWORD_PATTERN.matcher(maskedQuery).replaceAll("$1" + MASK);
            return url.replace(query, maskedQuery);
        } catch (Exception e) {
            return url.replaceAll("([?&][^=]+=)[^&]+", "$1" + MASK);
        }
    }

    /**
     * Masks common credential patterns in a free-text message or log entry.
     */
    public static String sanitizeMessage(String message) {
        if (message == null) return null;
        String result = BEARER_PATTERN.matcher(message).replaceAll("$1" + MASK);
        result = API_KEY_PATTERN.matcher(result).replaceAll("$1" + MASK);
        result = PASSWORD_PATTERN.matcher(result).replaceAll("$1" + MASK);
        result = TOKEN_PATTERN.matcher(result).replaceAll("$1" + MASK);
        return result;
    }

    /**
     * Returns a masked version of a secret value, showing only the first 4 chars.
     */
    public static String maskSecret(String secret) {
        if (secret == null || secret.length() < 4) return MASK;
        return secret.substring(0, 4) + "..." + MASK;
    }
}


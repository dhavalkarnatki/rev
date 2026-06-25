package com.pms.selfservice.integration.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.config.GeminiProperties;
import com.pms.selfservice.domain.dto.AiAnalysisResponse;
import com.pms.selfservice.domain.dto.JiraDraft;
import com.pms.selfservice.domain.dto.MappingHint;
import com.pms.selfservice.domain.model.AgentContext;
import com.pms.selfservice.integration.ai.model.GeminiRequest;
import com.pms.selfservice.integration.ai.model.GeminiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Calls the Gemini REST API (generateContent) with a structured prompt and
 * parses the deterministic JSON response into an {@link AiAnalysisResponse}.
 *
 * <p>Retry strategy: up to {@code maxRetries} attempts with exponential back-off
 * (500 ms, 1 s, 2 s …), capped at 5 s.
 */
@Slf4j
public class GeminiAiAgentClient implements AiAgentClient {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final GeminiProperties props;
    private final ObjectMapper      objectMapper;
    private final RestClient        restClient;
    private final PromptBuilder     promptBuilder;

    private final String resolvedBaseUrl;
    private final String pathTemplate;
    private final String resolvedModel;

    public GeminiAiAgentClient(GeminiProperties props,
                                RestClient.Builder restClientBuilder,
                                ObjectMapper objectMapper,
                                PromptBuilder promptBuilder) {
        this.props        = props;
        // Configure ObjectMapper to allow non-standard JSON escape sequences (e.g., \d in regex patterns)
        this.objectMapper = objectMapper.copy()
            .configure(com.fasterxml.jackson.core.JsonParser.Feature.ALLOW_BACKSLASH_ESCAPING_ANY_CHARACTER, true);
        this.promptBuilder = promptBuilder;

        this.resolvedBaseUrl = resolveBaseUrl(props.getBaseUrl());
        this.pathTemplate = resolvePathTemplate(props.getApiVersion());
        this.resolvedModel = resolveModel(props.getModel(), props.getApiVersion());

        if (!resolvedModel.equals(props.getModel())) {
            log.warn("Gemini model normalized for apiVersion={} configuredModel={} resolvedModel={}",
                props.getApiVersion(), props.getModel(), resolvedModel);
        }

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMs = props.getTimeoutSeconds() * 1000;
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);

        this.restClient = restClientBuilder
            .baseUrl(resolvedBaseUrl)
            .requestFactory(factory)
            .build();
    }

    @Override
    public AiAnalysisResponse analyze(AgentContext context) {
        long start = System.currentTimeMillis();
        log.info("AI analysis start submissionId={} model={} apiVersion={} baseUrl={}",
            context.getSubmissionId(), resolvedModel, props.getApiVersion(), resolvedBaseUrl);

        // Step 1: Get the structured analysis WITHOUT embedding XSLT (keeps response small and parseable).
        String analysisPrompt = promptBuilder.buildAnalysisWithoutXslt(context, objectMapper);
        String rawAnalysis = executeWithRetry(buildRequest(analysisPrompt, props.getMaxOutputTokens()), true);

        AiAnalysisResponse response = parseWithRepair(rawAnalysis, context.getSubmissionId(),
            System.currentTimeMillis() - start);

        // Step 2: If XSLT is required, request it in a dedicated call with a larger token budget.
        boolean xsltWanted = context.getInputFormat() != null
            && (context.getInputFormat().name().equals("JSON") || context.getInputFormat().name().equals("CSV"));
        boolean hasOutputTemplate  = context.getOutputTemplateContent() != null
            && !context.getOutputTemplateContent().isBlank();
        boolean hasReferenceXslt   = context.getReferenceXsltContent() != null
            && !context.getReferenceXsltContent().isBlank();

        if (xsltWanted || hasOutputTemplate || hasReferenceXslt) {
            try {
                String xsltPrompt  = promptBuilder.buildXsltOnly(context);
                String rawXsltJson = executeWithRetry(buildRequest(xsltPrompt, props.getXsltMaxOutputTokens()), false);
                String xslt = extractXslt(rawXsltJson);
                if (xslt != null && !xslt.isBlank()) {
                    // Post-process: enforce canonical namespace declarations from the reference XSLT
                    xslt = XsltPostProcessor.normalize(xslt, context.getReferenceXsltContent());
                    response = new AiAnalysisResponse(
                        response.submissionId(),
                        response.summary(),
                        response.identifiedFields(),
                        response.mappingHints(),
                        response.validationWarnings(),
                        response.jiraDraft(),
                        response.transformationHints(),
                        xslt,
                        response.recommendedNextSteps(),
                        response.processingTimeMs(),
                        response.aiEnhanced()
                    );
                }
            } catch (Exception e) {
                log.warn("XSLT generation call failed submissionId={} error={}", context.getSubmissionId(), e.getMessage());
                // Return the analysis anyway; UI will show transformation hints.
            }
        }

        log.info("AI analysis complete submissionId={} latencyMs={} aiEnhanced=true",
            context.getSubmissionId(), response.processingTimeMs());
        return response;
    }

    @Override
    public String generateXslt(String prompt) {
        log.info("XSLT generation start model={} apiVersion={} baseUrl={}",
            resolvedModel, props.getApiVersion(), resolvedBaseUrl);

        try {
            String rawXsltJson = executeWithRetry(buildRequest(prompt, props.getXsltMaxOutputTokens()), false);
            String xslt = extractXslt(rawXsltJson);
            
            if (xslt != null && !xslt.isBlank()) {
                log.info("XSLT generation completed successfully");
                return xslt;
            } else {
                log.warn("XSLT generation returned empty result");
                return "";
            }
        } catch (Exception e) {
            log.error("XSLT generation failed: {}", e.getMessage(), e);
            throw new RuntimeException("XSLT generation failed: " + e.getMessage(), e);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────

    private GeminiRequest buildRequest(String prompt, int maxOutputTokens) {
        return new GeminiRequest(
            List.of(new GeminiRequest.Content("user",
                List.of(new GeminiRequest.Part(prompt)))),
            new GeminiRequest.GenerationConfig(0.0, Math.max(256, maxOutputTokens))
        );
    }

    private String executeWithRetry(GeminiRequest req, boolean allowTruncated) {
        int maxAttempts = props.getMaxRetries() + 1;
        Exception last  = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return callGemini(req, allowTruncated);
            } catch (Exception e) {
                // Fail fast for non-retryable client errors (e.g., 404 due to wrong endpoint/model).
                if (!isRetryable(e)) {
                    throw e instanceof RuntimeException re ? re : new RuntimeException(e);
                }
                last = e;
                log.warn("Gemini call failed attempt={}/{} error={}", attempt, maxAttempts, e.getMessage());
                if (attempt < maxAttempts) backoff(attempt);
            }
        }
        throw new RuntimeException("Gemini API failed after " + maxAttempts + " attempts", last);
    }

    private AiAnalysisResponse parseWithRepair(String rawJson, String submissionId, long ms) {
        try {
            return parseStrict(rawJson, submissionId, ms);
        } catch (Exception parseError) {
            log.warn("Gemini returned invalid JSON; attempting repair submissionId={} error={}",
                submissionId, parseError.getMessage());
            String repairPrompt = promptBuilder.buildJsonRepair(rawJson);
            String repaired = executeWithRetry(buildRequest(repairPrompt, props.getMaxOutputTokens()), true);
            try {
                return parseStrict(repaired, submissionId, ms);
            } catch (Exception e2) {
                log.error("Failed to parse Gemini response after repair: {}", e2.getMessage());
                return fallbackResponse(submissionId, rawJson, ms);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private String extractXslt(String rawXsltJson) throws Exception {
        String json = extractFirstJsonObject(rawXsltJson);
        Map<String, Object> map = objectMapper.readValue(json, MAP_TYPE);
        Object xslt = map.get("xslt");
        return xslt != null ? xslt.toString() : null;
    }

    private String callGemini(GeminiRequest req, boolean allowTruncated) {
        byte[] rawResponse = restClient.post()
            .uri(uriBuilder -> uriBuilder
                .path(pathTemplate)
                .queryParam("key", props.getApiKey())
                .build(resolvedModel))
            // Some Gemini deployments prefer header-based auth; keep query param for backwards compatibility.
            .header("x-goog-api-key", props.getApiKey())
            .contentType(MediaType.APPLICATION_JSON)
            .body(req)
            .retrieve()
            .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(),
                (request, response) -> {
                    String body = null;
                    try {
                        body = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                    } catch (Exception ignored) {
                        // ignore body read failures; we still want status + URL
                    }
                    throw new GeminiHttpException(
                        response.getStatusCode().value(),
                        response.getStatusText(),
                        request.getURI(),
                        body
                    );
                })
            // Use byte[] to handle any content type (application/json, application/octet-stream, etc.)
            .body(byte[].class);

        if (rawResponse == null || rawResponse.length == 0) {
            throw new RuntimeException("Empty response from Gemini API");
        }

        byte[] bytes = rawResponse;

        GeminiResponse resp;
        try {
            resp = objectMapper.readValue(bytes, GeminiResponse.class);
        } catch (Exception e) {
            String raw = new String(bytes, StandardCharsets.UTF_8);
            throw new RestClientException("Failed to parse Gemini response JSON: " + e.getMessage()
                + " raw=" + (raw.length() > 2000 ? raw.substring(0, 2000) + "…" : raw), e);
        }

        // If Gemini indicates truncation:
        // - For analysis: allow it and let JSON-repair handle it.
        // - For XSLT-only: fail fast (partial XSLT is not useful).
        if (resp.candidates() != null && !resp.candidates().isEmpty()) {
            String finishReason = resp.candidates().get(0).finishReason();
            if (("MAX_TOKENS".equalsIgnoreCase(finishReason) || "RECITATION".equalsIgnoreCase(finishReason))
                && !allowTruncated) {
                throw new RuntimeException("Gemini response truncated (finishReason=" + finishReason + ")");
            }
            if ("MAX_TOKENS".equalsIgnoreCase(finishReason) && allowTruncated) {
                log.warn("Gemini response truncated (finishReason=MAX_TOKENS) — proceeding with repair flow");
            }
        }
        return resp.extractText();
    }

    private static boolean isRetryable(Exception e) {
        if (e instanceof GeminiHttpException ghe) {
            int code = ghe.statusCode;
            // Retry only for typical transient errors.
            return code == 408 || code == 429 || code >= 500;
        }
        // Network/serialization/etc. could still be transient.
        return true;
    }

    /**
     * Normalize baseUrl to avoid common misconfigurations like
     * https://generativelanguage.googleapis.com/v1beta + /v1beta/... (double version => 404).
     */
    static String resolveBaseUrl(String baseUrl) {
        String url = baseUrl == null ? "" : baseUrl.trim();
        if (url.isEmpty()) return "https://generativelanguage.googleapis.com";

        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        if (url.endsWith("/v1beta") || url.endsWith("/v1")) {
            url = url.substring(0, url.lastIndexOf('/'));
        }
        return url;
    }

    static String resolvePathTemplate(String apiVersion) {
        String v = apiVersion == null ? "" : apiVersion.trim();
        if (v.isEmpty()) v = "v1";
        while (v.startsWith("/")) v = v.substring(1);
        while (v.endsWith("/")) v = v.substring(0, v.length() - 1);
        return "/" + v + "/models/{model}:generateContent";
    }

    /**
     * Model name normalization for endpoint compatibility.
     * <p>
     * The Gemini v1 REST API does not always support the "-latest" aliases (e.g. gemini-1.5-pro-latest).
     * When using apiVersion=v1, we strip a trailing "-latest" so calls resolve to the stable model id.
     */
    static String resolveModel(String model, String apiVersion) {
        String m = model == null ? "" : model.trim();
        if (m.isEmpty()) m = "gemini-2.5-flash";

        // Allow callers to paste values from ListModels which return "models/<id>".
        if (m.startsWith("models/")) {
            m = m.substring("models/".length());
        }

        String v = apiVersion == null ? "" : apiVersion.trim();
        if (v.isEmpty()) v = "v1";
        while (v.startsWith("/")) v = v.substring(1);
        while (v.endsWith("/")) v = v.substring(0, v.length() - 1);

        if ("v1".equalsIgnoreCase(v) && m.endsWith("-latest")) {
            return m.substring(0, m.length() - "-latest".length());
        }

        // Your key's ListModels output (as of 2026-06-01) shows v1 supports gemini-2.5-* models.
        // The older gemini-1.5-* ids are not found for v1 in your environment, so we alias them.
        if ("v1".equalsIgnoreCase(v) && (m.startsWith("gemini-1.5-") || m.startsWith("gemini-1.0-") || m.equals("gemini-pro"))) {
            return "gemini-2.5-flash";
        }
        return m;
    }

    static final class GeminiHttpException extends RestClientException {
        final int statusCode;
        final URI uri;
        final String responseBody;

        GeminiHttpException(int statusCode, String statusText, URI uri, String responseBody) {
            super(buildMessage(statusCode, statusText, uri, responseBody));
            this.statusCode = statusCode;
            this.uri = uri;
            this.responseBody = responseBody;
        }

        private static String buildMessage(int statusCode, String statusText, URI uri, String body) {
            String abbreviated = body;
            if (abbreviated != null && abbreviated.length() > 1500) {
                abbreviated = abbreviated.substring(0, 1500) + "…";
            }
            return "Gemini HTTP error: " + statusCode + " " + statusText
                + " url=" + uri
                + (abbreviated != null && !abbreviated.isBlank() ? " body=" + abbreviated : "");
        }
    }

    @SuppressWarnings("unchecked")
    private AiAnalysisResponse parseStrict(String rawJson, String submissionId, long ms) throws Exception {
        String json = extractFirstJsonObject(rawJson);
        Map<String, Object> map = objectMapper.readValue(json, MAP_TYPE);

        List<String> identifiedFields    = castList(map.get("identifiedFields"), String.class);
        List<String> validationWarnings  = castList(map.get("validationWarnings"), String.class);
        List<String> transformationHints = castList(map.get("transformationHints"), String.class);
        List<String> nextSteps           = castList(map.get("recommendedNextSteps"), String.class);

        List<MappingHint> mappingHints = parseMappingHints(map.get("mappingHints"));
        JiraDraft         jiraDraft    = parseJiraDraft(map.get("jiraDraft"));
        String            xslt         = (String) map.get("xslt");

        return new AiAnalysisResponse(
            submissionId,
            (String) map.getOrDefault("summary", ""),
            identifiedFields, mappingHints, validationWarnings,
            jiraDraft, transformationHints, xslt, nextSteps, ms, true
        );
    }

    /**
     * Gemini sometimes returns JSON wrapped in markdown code fences (```json ... ```)
     * or with extra leading/trailing prose. This extracts the first JSON object so
     * downstream parsing remains robust.
     */
    static String extractFirstJsonObject(String text) {
        if (text == null) return null;
        String s = text.trim();
        if (s.isEmpty()) return s;

        // Strip markdown fences if present.
        if (s.startsWith("```")) {
            int firstNl = s.indexOf('\n');
            if (firstNl > 0) {
                s = s.substring(firstNl + 1);
            }
            int fenceEnd = s.lastIndexOf("```");
            if (fenceEnd >= 0) {
                s = s.substring(0, fenceEnd);
            }
            s = s.trim();
        }

        // If the result is already a JSON object, return as-is.
        if (s.startsWith("{") && s.endsWith("}")) return s;

        // Otherwise, extract the first {...} block.
        int start = s.indexOf('{');
        int end = s.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return s.substring(start, end + 1).trim();
        }
        return s;
    }

    @SuppressWarnings("unchecked")
    private List<MappingHint> parseMappingHints(Object raw) {
        if (!(raw instanceof List<?> list)) return List.of();
        return list.stream()
            .filter(Map.class::isInstance)
            .map(m -> {
                Map<String, Object> h = (Map<String, Object>) m;
                return new MappingHint(
                    str(h, "sourceField"), str(h, "targetField"),
                    toDouble(h.get("confidence")), str(h, "notes")
                );
            })
            .toList();
    }

    @SuppressWarnings("unchecked")
    private JiraDraft parseJiraDraft(Object raw) {
        if (!(raw instanceof Map<?,?> m)) return null;
        Map<String, Object> map = (Map<String, Object>) m;
        return new JiraDraft(str(map, "summary"), str(map, "description"),
            str(map, "priority"), str(map, "issueType"));
    }

    @SuppressWarnings("unchecked")
    private <T> List<T> castList(Object raw, Class<T> type) {
        if (!(raw instanceof List<?> list)) return List.of();
        return list.stream().filter(type::isInstance).map(type::cast).toList();
    }

    private AiAnalysisResponse fallbackResponse(String submissionId, String raw, long ms) {
        return new AiAnalysisResponse(submissionId,
            "AI analysis completed but response could not be fully parsed. Raw: "
                + (raw != null && raw.length() > 200 ? raw.substring(0, 200) + "…" : raw),
            List.of(), List.of(), List.of("AI response parse error — manual review recommended"),
            null, List.of(), null, List.of(), ms, true);
    }

    private static String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v instanceof String s ? s : v != null ? v.toString() : null;
    }

    private static double toDouble(Object v) {
        if (v instanceof Number n) return n.doubleValue();
        try { return v != null ? Double.parseDouble(v.toString()) : 0.0; }
        catch (Exception e) { return 0.0; }
    }

    private static void backoff(int attempt) {
        long sleep = Math.min((long) Math.pow(2, attempt) * 500L, 5_000L);
        try { Thread.sleep(sleep); }
        catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
    }
}

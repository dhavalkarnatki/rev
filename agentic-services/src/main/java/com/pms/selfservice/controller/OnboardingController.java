package com.pms.selfservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pms.selfservice.config.FileUploadProperties;
import com.pms.selfservice.domain.dto.AiAnalysisResponse;
import com.pms.selfservice.domain.dto.ApiResponse;
import com.pms.selfservice.domain.dto.ConnectionTestResponse;
import com.pms.selfservice.domain.dto.SubmissionResponse;
import com.pms.selfservice.domain.model.ConnectionTestRequest;
import com.pms.selfservice.domain.model.OnboardingSubmissionRequest;
import com.pms.selfservice.integration.ai.SampleXsltGenerator;
import com.pms.selfservice.service.AiOnboardingAgentService;
import com.pms.selfservice.service.ConnectionTestService;
import com.pms.selfservice.service.OnboardingSubmissionService;
import com.pms.selfservice.service.XsltTransformService;
import com.pms.selfservice.util.FileValidationUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * REST controller for all onboarding operations.
 *
 * <pre>
 * POST   /api/onboarding/submissions                    — create submission (multipart)
 * GET    /api/onboarding/submissions                    — list all submissions
 * GET    /api/onboarding/submissions/{id}               — get submission by ID
 * POST   /api/onboarding/test-connection                — live connectivity test
 * POST   /api/onboarding/ai/analyze/{submissionId}      — AI-powered analysis
 * </pre>
 */
@Slf4j
@RestController
@RequestMapping("/api/onboarding")
@RequiredArgsConstructor
public class OnboardingController {

    private final OnboardingSubmissionService submissionService;
    private final ConnectionTestService       connectionTestService;
    private final AiOnboardingAgentService    aiAgentService;
    private final XsltTransformService        xsltTransformService;
    private final FileUploadProperties        fileUploadProperties;
    private final ObjectMapper                objectMapper;

    /**
     * Creates a new onboarding submission.
     * Accepts multipart/form-data: "submission" JSON part + optional "sampleFile".
     */
    @PostMapping(value = "/submissions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<SubmissionResponse>> createSubmission(
            @RequestPart("submission") String submissionJson,
            @RequestPart(value = "sampleFile", required = false) MultipartFile sampleFile) throws Exception {

        OnboardingSubmissionRequest request = objectMapper.readValue(
            submissionJson, OnboardingSubmissionRequest.class);

        // Validate file if present
        if (sampleFile != null && !sampleFile.isEmpty()) {
            FileValidationUtils.validate(sampleFile, fileUploadProperties);
        }

        log.info("POST /api/onboarding/submissions property={} pms={}",
            request.getPropertyName(), request.getPmsType());

        SubmissionResponse response = submissionService.submit(request, sampleFile);
        HttpStatus status = response.status().name().startsWith("JIRA") || response.status().name().equals("VALIDATED")
            ? HttpStatus.CREATED : HttpStatus.ACCEPTED;

        return ResponseEntity.status(status).body(ApiResponse.ok("Submission created", response));
    }

    /**
     * Creates a new onboarding submission via JSON body (no file upload).
     */
    @PostMapping(value = "/submissions", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<SubmissionResponse>> createSubmissionJson(
            @Valid @RequestBody OnboardingSubmissionRequest request) {

        log.info("POST /api/onboarding/submissions (JSON) property={} pms={}",
            request.getPropertyName(), request.getPmsType());

        SubmissionResponse response = submissionService.submit(request, null);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.ok("Submission created", response));
    }

    /** Lists all submissions. */
    @GetMapping("/submissions")
    public ResponseEntity<ApiResponse<List<SubmissionResponse>>> listSubmissions() {
        List<SubmissionResponse> all = submissionService.findAll();
        return ResponseEntity.ok(ApiResponse.ok(all.size() + " submissions found", all));
    }

    /** Gets a single submission by ID. */
    @GetMapping("/submissions/{id}")
    public ResponseEntity<ApiResponse<SubmissionResponse>> getSubmission(@PathVariable String id) {
        return submissionService.findById(id)
            .map(s -> ResponseEntity.ok(ApiResponse.ok(s)))
            .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("Submission not found: " + id, "NOT_FOUND")));
    }

    /**
     * Performs a live connectivity test without creating a submission.
     */
    @PostMapping("/test-connection")
    public ResponseEntity<ApiResponse<ConnectionTestResponse>> testConnection(
            @Valid @RequestBody ConnectionTestRequest request) {

        log.info("POST /api/onboarding/test-connection method={}", request.getMethod());
        ConnectionTestResponse result = connectionTestService.test(request);
        HttpStatus status = result.connected() ? HttpStatus.OK : HttpStatus.BAD_GATEWAY;
        return ResponseEntity.status(status).body(ApiResponse.ok(result));
    }

    /**
     * Runs AI-powered analysis on an existing submission.
     * Optionally accepts a sampleFile, outputTemplate, and referenceXslt.
     *
     * <p>The {@code referenceXslt} is an existing XSLT (e.g. the downloaded sample-reference.xslt)
     * that the AI uses as a STYLE GUIDE — it adopts the same namespace declarations, template
     * structure, and transformation patterns when generating the new XSLT.</p>
     */
    @PostMapping(value = "/ai/analyze/{submissionId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AiAnalysisResponse>> analyzeWithFile(
            @PathVariable String submissionId,
            @RequestPart(value = "sampleFile", required = false) MultipartFile sampleFile,
            @RequestPart(value = "outputTemplate", required = false) MultipartFile outputTemplate,
            @RequestPart(value = "referenceXslt", required = false) MultipartFile referenceXslt) {

        if (sampleFile != null && !sampleFile.isEmpty()) {
            FileValidationUtils.validate(sampleFile, fileUploadProperties);
        }
        if (outputTemplate != null && !outputTemplate.isEmpty()) {
            FileValidationUtils.validateOutputTemplate(outputTemplate, fileUploadProperties.getMaxSizeMb());
        }
        if (referenceXslt != null && !referenceXslt.isEmpty()) {
            FileValidationUtils.validateReferenceXslt(referenceXslt, fileUploadProperties.getMaxSizeMb());
        }

        log.info("POST /api/onboarding/ai/analyze/{} sampleFile={} outputTemplate={} referenceXslt={}",
                submissionId,
                sampleFile != null ? sampleFile.getOriginalFilename() : "none",
                outputTemplate != null ? outputTemplate.getOriginalFilename() : "none",
                referenceXslt != null ? referenceXslt.getOriginalFilename() : "none");

        AiAnalysisResponse result = aiAgentService.analyze(submissionId, sampleFile, outputTemplate, referenceXslt);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    /**
     * Runs AI-powered analysis — JSON-only variant (no file upload).
     */
    @PostMapping(value = "/ai/analyze/{submissionId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<AiAnalysisResponse>> analyze(@PathVariable String submissionId) {
        log.info("POST /api/onboarding/ai/analyze/{} (no file)", submissionId);
        AiAnalysisResponse result = aiAgentService.analyze(submissionId, null, null, null);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    /**
     * Returns a comprehensive, well-commented sample/reference XSLT file as a download.
     *
     * <p>The sample XSLT demonstrates:</p>
     * <ul>
     *   <li>Correct namespace declarations including {@code xmlns:xs} and {@code xmlns:fn}</li>
     *   <li>A source-driven {@code match="/"} root template for JSON→XML input</li>
     *   <li>JSON→XML conversion rules the developer must follow when writing XPath expressions</li>
     *   <li>Common transformation patterns: date splitting, status mapping, attribute output, etc.</li>
     * </ul>
     */
    @GetMapping("/ai/sample-xslt")
    public ResponseEntity<byte[]> getSampleXslt() {
        log.info("GET /api/onboarding/ai/sample-xslt");
        byte[] content = SampleXsltGenerator.generate().getBytes(StandardCharsets.UTF_8);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_XML);
        headers.setContentDisposition(
            ContentDisposition.attachment().filename("sample-reference.xslt").build());
        headers.setContentLength(content.length);

        return ResponseEntity.ok().headers(headers).body(content);
    }

    /**
     * Applies an XSLT stylesheet to a JSON input file.
     *
     * <p>This endpoint avoids Saxon {@code xsl:initial-template} context issues by first converting
     * the JSON to the assumed source XML format and then applying the XSLT with that XML as the
     * source document using a standard JAXP transformer (no Saxon required on the server side).
     *
     * <p>The JSON is converted to XML following the canonical rules:
     * <ul>
     *   <li>Root element is {@code <root>}</li>
     *   <li>JSON keys → child element names</li>
     *   <li>JSON arrays → repeated elements with the parent key name</li>
     * </ul>
     *
     * @param jsonFile  multipart file containing the raw JSON payload (e.g. raw.json)
     * @param xsltFile  multipart file containing the XSLT stylesheet
     * @return transformed XML output
     */
    @PostMapping(value = "/ai/apply-xslt", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, String>>> applyXslt(
            @RequestPart("jsonFile") MultipartFile jsonFile,
            @RequestPart("xsltFile") MultipartFile xsltFile) {

        log.info("POST /api/onboarding/ai/apply-xslt jsonFile={} xsltFile={}",
                jsonFile.getOriginalFilename(), xsltFile.getOriginalFilename());
        try {
            String jsonContent  = new String(jsonFile.getBytes(), StandardCharsets.UTF_8);
            String xsltContent  = new String(xsltFile.getBytes(), StandardCharsets.UTF_8);

            String transformed = xsltTransformService.applyXsltToJson(jsonContent, xsltContent);
            return ResponseEntity.ok(ApiResponse.ok(
                    "Transformation successful",
                    Map.of("result", transformed)));

        } catch (Exception e) {
            log.error("XSLT transformation failed: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(
                            "Transformation failed: " + e.getMessage(),
                            "XSLT_TRANSFORM_ERROR"));
        }
    }
}


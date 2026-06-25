package com.pms.selfservice.controller;

import com.pms.selfservice.config.FileUploadProperties;
import com.pms.selfservice.domain.dto.ApiResponse;
import com.pms.selfservice.integration.ai.adaptation.XsltAdaptationService;
import com.pms.selfservice.integration.ai.domain.DomainDetector;
import com.pms.selfservice.util.FileValidationUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

/**
 * REST controller for XSLT adaptation using generic templates.
 *
 * <pre>
 * POST   /api/xslt-adaptation                     — adapt XSLT to work with raw JSON
 * </pre>
 */
@Slf4j
@RestController
@RequestMapping("/api/xslt-adaptation")
@RequiredArgsConstructor
public class XsltAdaptationController {

    private final XsltAdaptationService xsltAdaptationService;
    private final FileUploadProperties fileUploadProperties;

    /**
     * Adapts a generic XSLT template to work with a specific raw JSON structure.
     * The system automatically detects the business domain and selects the appropriate generic template.
     *
     * @param rawJsonFile Multipart file containing the raw JSON source data
     * @return Adapted XSLT that transforms the raw JSON to the canonical output schema
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<XsltAdaptationService.XsltAdaptationResponse>> adaptXslt(
            @RequestPart("rawJsonFile") MultipartFile rawJsonFile,
            @RequestParam(name = "domainOverride", required = false) String domainOverride) {

        FileValidationUtils.validate(rawJsonFile, fileUploadProperties);
        log.info("POST /api/xslt-adaptation rawJsonFile={} domainOverride={}",
            rawJsonFile.getOriginalFilename(), domainOverride);

        try {
            String rawJson = new String(rawJsonFile.getBytes(), StandardCharsets.UTF_8);
            DomainDetector.BusinessDomain hint = parseDomainOverride(domainOverride);
            XsltAdaptationService.XsltAdaptationResponse response = xsltAdaptationService.adaptXslt(rawJson, hint);

            String msg = response.isDomainMismatch()
                ? "Domain mismatch detected — XSLT generated for: " + response.getUsedDomain()
                : "XSLT adapted successfully for domain: " + response.getUsedDomain();
            return ResponseEntity.ok(ApiResponse.ok(msg, response));

        } catch (Exception e) {
            log.error("XSLT adaptation failed: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(
                    "XSLT adaptation failed: " + e.getMessage(),
                    "XSLT_ADAPTATION_ERROR"));
        }
    }

    /**
     * Adapts XSLT using raw JSON as string body (no file upload).
     * Useful for testing and programmatic access.
     *
     * @param rawJson Raw JSON string
     * @return Adapted XSLT
     */
    @PostMapping(value = "/from-json", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<XsltAdaptationService.XsltAdaptationResponse>> adaptXsltFromJson(
            @RequestBody String rawJson,
            @RequestParam(name = "domainOverride", required = false) String domainOverride) {

        log.info("POST /api/xslt-adaptation/from-json domainOverride={}", domainOverride);

        try {
            DomainDetector.BusinessDomain hint = parseDomainOverride(domainOverride);
            XsltAdaptationService.XsltAdaptationResponse response = xsltAdaptationService.adaptXslt(rawJson, hint);

            String msg = response.isDomainMismatch()
                ? "Domain mismatch detected — XSLT generated for: " + response.getUsedDomain()
                : "XSLT adapted successfully for domain: " + response.getUsedDomain();
            return ResponseEntity.ok(ApiResponse.ok(msg, response));

        } catch (Exception e) {
            log.error("XSLT adaptation failed: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(
                    "XSLT adaptation failed: " + e.getMessage(),
                    "XSLT_ADAPTATION_ERROR"));
        }
    }

    /**
     * Parses the domainOverride string into a BusinessDomain enum value.
     * Returns null (auto-detect) if the value is blank or "AUTO_DETECT".
     */
    private DomainDetector.BusinessDomain parseDomainOverride(String domainOverride) {
        if (domainOverride == null || domainOverride.isBlank() || "AUTO_DETECT".equalsIgnoreCase(domainOverride)) {
            return null;
        }
        try {
            return DomainDetector.BusinessDomain.valueOf(domainOverride.toUpperCase());
        } catch (IllegalArgumentException e) {
            log.warn("Unknown domainOverride value '{}' — falling back to auto-detection", domainOverride);
            return null;
        }
    }
}

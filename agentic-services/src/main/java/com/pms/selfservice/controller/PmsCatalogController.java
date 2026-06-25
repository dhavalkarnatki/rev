package com.pms.selfservice.controller;

import com.pms.selfservice.domain.dto.ApiResponse;
import com.pms.selfservice.domain.dto.FormSchemaResponse;
import com.pms.selfservice.domain.dto.PmsTypeSummary;
import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.enums.PmsType;
import com.pms.selfservice.service.PmsSchemaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller exposing the PMS type catalog and dynamic form schemas.
 *
 * <pre>
 * GET  /api/pms/types                          — list all PMS types
 * GET  /api/pms/types/{type}/form-schema       — get full schema for a PMS type
 * GET  /api/pms/types/{type}/form-schema?method=API_PULL — filter by connectivity method
 * </pre>
 */
@Slf4j
@RestController
@RequestMapping("/api/pms")
@RequiredArgsConstructor
public class PmsCatalogController {

    private final PmsSchemaService pmsSchemaService;

    /**
     * Returns the catalog of all supported PMS types with their display names,
     * descriptions and supported connectivity methods.
     */
    @GetMapping("/types")
    public ResponseEntity<ApiResponse<List<PmsTypeSummary>>> getAllPmsTypes() {
        log.debug("GET /api/pms/types");
        List<PmsTypeSummary> types = pmsSchemaService.getAllPmsTypes();
        return ResponseEntity.ok(ApiResponse.ok("Retrieved " + types.size() + " PMS types", types));
    }

    /**
     * Returns the dynamic form schema for the given PMS type.
     * Optionally filter fields by connectivity method.
     *
     * @param type   PMS type enum value
     * @param method optional connectivity method (API_PULL, API_PUSH, SFTP)
     */
    @GetMapping("/types/{type}/form-schema")
    public ResponseEntity<ApiResponse<FormSchemaResponse>> getFormSchema(
            @PathVariable PmsType type,
            @RequestParam(required = false) ConnectivityMethod method) {

        log.debug("GET /api/pms/types/{}/form-schema method={}", type, method);
        FormSchemaResponse schema = pmsSchemaService.getFormSchema(type, method);
        return ResponseEntity.ok(ApiResponse.ok(schema));
    }
}


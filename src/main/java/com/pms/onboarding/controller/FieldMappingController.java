package com.pms.onboarding.controller;

import com.pms.onboarding.dto.ApiResponse;
import com.pms.onboarding.dto.request.UpdateMappingRequest;
import com.pms.onboarding.dto.response.FieldMappingResponse;
import com.pms.onboarding.service.FieldMappingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/onboardings/{id}/mapping")
@RequiredArgsConstructor
public class FieldMappingController {

    private static final Logger log = LoggerFactory.getLogger(FieldMappingController.class);

    private final FieldMappingService fieldMappingService;

    @GetMapping
    public ApiResponse<List<FieldMappingResponse>> getMappings(@PathVariable String id) {
        log.info("getMappings: id={}", id);
        return ApiResponse.success(fieldMappingService.getMappings(id));
    }

    @PutMapping
    public ApiResponse<Void> updateMappings(
            @PathVariable String id,
            @Valid @RequestBody UpdateMappingRequest request) {
        log.info("updateMappings: id={}, changes={}", id, request.mappingChanges().size());
        fieldMappingService.updateMappings(id, request);
        return ApiResponse.message("Mapping updated successfully");
    }
}

package com.pms.selfservice.service;

import com.pms.selfservice.domain.dto.FormSchemaResponse;
import com.pms.selfservice.domain.dto.PmsTypeSummary;
import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.enums.PmsType;
import com.pms.selfservice.service.schema.DefaultPmsSchemaRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * Provides PMS type catalog and dynamic form schemas.
 */
@Service
@RequiredArgsConstructor
public class PmsSchemaService {

    private static final String SCHEMA_VERSION = "1.0";

    private final DefaultPmsSchemaRegistry registry;

    /** Returns summary list of all supported PMS types. */
    public List<PmsTypeSummary> getAllPmsTypes() {
        return Arrays.stream(PmsType.values())
            .map(type -> new PmsTypeSummary(
                type,
                type.getDisplayName(),
                type.getDescription(),
                registry.getSupportedConnectivityMethods(type)
                    .stream().map(ConnectivityMethod::name).toList()
            ))
            .toList();
    }

    /** Returns the dynamic form schema for a specific PMS type and optional connectivity method. */
    public FormSchemaResponse getFormSchema(PmsType type, ConnectivityMethod method) {
        List<ConnectivityMethod> supportedMethods = registry.getSupportedConnectivityMethods(type);

        if (method != null && !supportedMethods.contains(method)) {
            throw new IllegalArgumentException(
                "PMS type " + type + " does not support connectivity method " + method
                + ". Supported: " + supportedMethods);
        }

        return new FormSchemaResponse(
            type,
            type.getDisplayName(),
            supportedMethods,
            registry.getFields(type, method),
            SCHEMA_VERSION
        );
    }
}


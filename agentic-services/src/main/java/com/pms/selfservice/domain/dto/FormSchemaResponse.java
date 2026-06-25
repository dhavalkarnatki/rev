package com.pms.selfservice.domain.dto;

import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.enums.PmsType;
import com.pms.selfservice.domain.model.FormField;

import java.util.List;

/**
 * Form schema returned for a given PMS type and optional connectivity method.
 */
public record FormSchemaResponse(
        PmsType pmsType,
        String pmsDisplayName,
        List<ConnectivityMethod> supportedConnectivityMethods,
        List<FormField> fields,
        String schemaVersion
) {}


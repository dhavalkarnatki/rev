package com.pms.selfservice.service.schema;

import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.enums.PmsType;
import com.pms.selfservice.domain.model.FormField;

import java.util.List;

/**
 * Strategy contract for providing form fields per PMS type.
 * Implement this interface (and register as a Spring bean) to add support for a new PMS type
 * without touching any other class.
 */
public interface PmsSchemaProvider {
    PmsType getSupportedType();
    List<ConnectivityMethod> getSupportedConnectivityMethods();
    List<FormField> getFields(ConnectivityMethod method);
}


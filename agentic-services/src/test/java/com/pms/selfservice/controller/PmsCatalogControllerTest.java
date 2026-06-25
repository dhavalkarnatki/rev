package com.pms.selfservice.controller;

import com.pms.selfservice.domain.enums.ConnectivityMethod;
import com.pms.selfservice.domain.enums.PmsType;
import com.pms.selfservice.service.PmsSchemaService;
import com.pms.selfservice.service.schema.DefaultPmsSchemaRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PmsCatalogController.class)
@Import({PmsSchemaService.class, DefaultPmsSchemaRegistry.class})
class PmsCatalogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void getAllPmsTypes_returnsAllTypes() throws Exception {
        mockMvc.perform(get("/api/pms/types").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data", hasSize(PmsType.values().length)));
    }

    @Test
    void getFormSchema_withoutMethod_returnsAllFields() throws Exception {
        mockMvc.perform(get("/api/pms/types/MEWS/form-schema").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.pmsType").value("MEWS"))
            .andExpect(jsonPath("$.data.fields", not(empty())));
    }

    @Test
    void getFormSchema_withMethod_returnsFilteredFields() throws Exception {
        mockMvc.perform(get("/api/pms/types/MEWS/form-schema")
                .param("method", "API_PULL")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.pmsType").value("MEWS"))
            .andExpect(jsonPath("$.data.fields", not(empty())));
    }

    @Test
    void getFormSchema_unsupportedMethod_returns400() throws Exception {
        // CLOCK_PMS only supports API_PULL, not SFTP
        mockMvc.perform(get("/api/pms/types/CLOCK_PMS/form-schema")
                .param("method", "SFTP")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void getFormSchema_invalidPmsType_returns400() throws Exception {
        mockMvc.perform(get("/api/pms/types/UNKNOWN_PMS/form-schema").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest());
    }

    @Test
    void customPmsType_supportsAllThreeMethods() throws Exception {
        mockMvc.perform(get("/api/pms/types/CUSTOM/form-schema").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.supportedConnectivityMethods",
                containsInAnyOrder("API_PULL", "API_PUSH", "SFTP")));
    }
}


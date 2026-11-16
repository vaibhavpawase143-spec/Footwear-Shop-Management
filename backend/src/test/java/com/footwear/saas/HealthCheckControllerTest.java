package com.footwear.saas;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HealthCheckControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("GET /api/v1/health without tenant header should return UP and none")
    void testHealthWithoutTenant() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.tenantResolved").value(false))
                .andExpect(jsonPath("$.data.currentTenant").value("none"));
    }

    @Test
    @DisplayName("GET /api/v1/health with X-Tenant-ID header should resolve current tenant")
    void testHealthWithTenantHeader() throws Exception {
        mockMvc.perform(get("/api/v1/health")
                        .header("X-Tenant-ID", "tenant-alpha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.tenantResolved").value(true))
                .andExpect(jsonPath("$.data.currentTenant").value("tenant-alpha"));
    }
}


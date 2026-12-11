package com.footwear.saas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.tenant.dto.TenantOnboardingRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LiveWalkthrough500RegressionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Freshly onboarded shop can call billing/customization, reports/score, pos/sales, and pos/products/search without 500")
    void freshShopEndpointsShouldNotReturn500() throws Exception {
        String suffix = String.valueOf(System.currentTimeMillis()).substring(7);
        String subdomain = "fresh-500-" + suffix;

        TenantOnboardingRequest request = TenantOnboardingRequest.builder()
                .shopName("Patil Footwear Test " + suffix)
                .subdomain(subdomain)
                .phone("9822012345")
                .email("shop-" + suffix + "@patilfootwear.in")
                .city("Pune")
                .state("Maharashtra")
                .country("India")
                .ownerUsername("patil_" + suffix)
                .ownerEmail("owner-" + suffix + "@patilfootwear.in")
                .ownerPassword("Patil@1234")
                .ownerFirstName("Vaibhav")
                .ownerLastName("Patil")
                .build();

        MvcResult onboardRes = mockMvc.perform(post("/api/v1/tenants/onboard")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        JsonNode data = objectMapper.readTree(onboardRes.getResponse().getContentAsString()).get("data");
        String token = data.get("accessToken").asText();
        String tenantId = data.get("user").get("tenantId").asText();

        // 1. Billing customization
        mockMvc.perform(get("/api/v1/billing/customization")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 2. Reports score on fresh shop (no score row yet)
        mockMvc.perform(get("/api/v1/reports/score")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 3. POS sales listing with null search
        mockMvc.perform(get("/api/v1/pos/sales")
                        .param("page", "0")
                        .param("size", "5")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 4. POS products search before any location/GRN exists
        mockMvc.perform(get("/api/v1/pos/products/search")
                        .param("query", "")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}

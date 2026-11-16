package com.footwear.saas;

import com.footwear.saas.modules.tenant.repository.TenantRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class FootwearSaasApplicationTests {

    @Autowired
    private TenantRepository tenantRepository;

    @Test
    @DisplayName("Context loads successfully and Flyway migration seeded default tenant")
    void contextLoads() {
        assertThat(tenantRepository).isNotNull();
        // Flyway V1 migration seeds 'tenant-demo'
        assertThat(tenantRepository.existsById("tenant-demo")).isTrue();
    }
}


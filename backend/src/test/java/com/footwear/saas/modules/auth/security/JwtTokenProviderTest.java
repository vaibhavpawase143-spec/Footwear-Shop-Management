package com.footwear.saas.modules.auth.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    @Test
    @DisplayName("Fails fast in prod when JWT secret is default placeholder or shorter than 64 bytes")
    void rejectsWeakOrDefaultSecretInProd() {
        MockEnvironment prodEnv = new MockEnvironment().withProperty("spring.profiles.active", "prod");
        prodEnv.setActiveProfiles("prod");

        assertThatThrownBy(() -> new JwtTokenProvider(JwtTokenProvider.DEFAULT_DEV_SECRET, 900000L, prodEnv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Production JWT_SECRET");

        assertThatThrownBy(() -> new JwtTokenProvider("short-secret", 900000L, prodEnv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("64 UTF-8 bytes");

        String strongSecret = "a".repeat(64);
        assertThatNoException().isThrownBy(() -> new JwtTokenProvider(strongSecret, 900000L, prodEnv));
    }

    @Test
    @DisplayName("Allows default dev/test secret in non-prod profiles")
    void allowsDefaultSecretInNonProd() {
        MockEnvironment testEnv = new MockEnvironment();
        testEnv.setActiveProfiles("test");

        assertThatNoException().isThrownBy(
                () -> new JwtTokenProvider(JwtTokenProvider.DEFAULT_DEV_SECRET, 900000L, testEnv));
    }
}

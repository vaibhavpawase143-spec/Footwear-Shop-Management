package com.footwear.saas.config;

import com.footwear.saas.modules.auth.security.AuthenticationRateLimitingFilter;
import com.footwear.saas.modules.auth.security.EmailVerificationEnforcementFilter;
import com.footwear.saas.modules.auth.security.JwtAuthenticationFilter;
import com.footwear.saas.modules.pos.security.PublicInvoiceRateLimitingFilter;
import com.footwear.saas.multitenancy.TenantFilter;
import com.footwear.saas.multitenancy.TenantLicenseFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final AuthenticationRateLimitingFilter authenticationRateLimitingFilter;
    private final PublicInvoiceRateLimitingFilter publicInvoiceRateLimitingFilter;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final TenantFilter tenantFilter;
    private final TenantLicenseFilter tenantLicenseFilter;
    private final EmailVerificationEnforcementFilter emailVerificationEnforcementFilter;
    private final CorsConfigurationSource corsConfigurationSource;

    public SecurityConfig(
            AuthenticationRateLimitingFilter authenticationRateLimitingFilter,
            PublicInvoiceRateLimitingFilter publicInvoiceRateLimitingFilter,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            TenantFilter tenantFilter,
            TenantLicenseFilter tenantLicenseFilter,
            EmailVerificationEnforcementFilter emailVerificationEnforcementFilter,
            CorsConfigurationSource corsConfigurationSource
    ) {
        this.authenticationRateLimitingFilter = authenticationRateLimitingFilter;
        this.publicInvoiceRateLimitingFilter = publicInvoiceRateLimitingFilter;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.tenantFilter = tenantFilter;
        this.tenantLicenseFilter = tenantLicenseFilter;
        this.emailVerificationEnforcementFilter = emailVerificationEnforcementFilter;
        this.corsConfigurationSource = corsConfigurationSource;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint() {
        return (request, response, authException) ->
                SecurityResponseUtils.writeErrorResponse(
                        response,
                        HttpStatus.UNAUTHORIZED,
                        "Unauthorized: " + authException.getMessage()
                );
    }

    @Bean
    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, accessDeniedException) ->
                SecurityResponseUtils.writeErrorResponse(
                        response,
                        HttpStatus.FORBIDDEN,
                        "Access Denied: " + accessDeniedException.getMessage()
                );
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint())
                        .accessDeniedHandler(accessDeniedHandler())
                )
                .authorizeHttpRequests(auth -> auth
                        // Public Endpoints
                        .requestMatchers("/api/v1/health/**").permitAll()
                        .requestMatchers("/api/v1/public/**").permitAll()
                        .requestMatchers("/api/v1/license/export/download").permitAll()
                        .requestMatchers("/api/v1/backup/download").permitAll()
                        .requestMatchers(
                                "/api/v1/auth/login",
                                "/api/v1/auth/register",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/logout",
                                "/api/v1/auth/invitation/accept",
                                "/api/v1/auth/forgot-password",
                                "/api/v1/auth/reset-password",
                                "/api/v1/auth/verify-email",
                                "/api/v1/auth/resend-verification"
                        ).permitAll()
                        .requestMatchers("/api/v1/tenants/onboard").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()

                        // Super Admin Exclusive Endpoints
                        .requestMatchers("/api/v1/admin/**").hasRole("SUPER_ADMIN")

                        // Authenticated Operations
                        .requestMatchers("/api/v1/auth/me").authenticated()
                        .requestMatchers("/api/v1/tenant/**").authenticated()
                        .requestMatchers("/api/v1/catalog/**").authenticated()
                        .requestMatchers("/api/v1/inventory/**").authenticated()
                        .requestMatchers("/api/v1/pos/**").authenticated()
                        .requestMatchers("/api/v1/license/**").authenticated()
                        .anyRequest().authenticated()
                )
                // Filter ordering: Rate Limiting -> JWT authentication -> Tenant context -> Tenant license -> Email Verification -> standard chain
                .addFilterBefore(authenticationRateLimitingFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(publicInvoiceRateLimitingFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(jwtAuthenticationFilter, AuthenticationRateLimitingFilter.class)
                .addFilterAfter(tenantFilter, JwtAuthenticationFilter.class)
                .addFilterAfter(tenantLicenseFilter, TenantFilter.class)
                .addFilterAfter(emailVerificationEnforcementFilter, TenantLicenseFilter.class);

        return http.build();
    }
}

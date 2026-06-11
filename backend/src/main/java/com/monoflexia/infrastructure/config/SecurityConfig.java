package com.monoflexia.infrastructure.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Collection;
import java.util.List;

/**
 * Central security configuration.
 *
 * Highlights:
 *  - Stateless JWT RS256 resource server.
 *  - Issuer claim validated on every incoming token (C4).
 *  - Public key loaded once at startup and cached (C1 / performance).
 *  - Security response headers (HSTS, CSP, X-Frame-Options, etc.) (A5).
 *  - CORS restricted to localhost:3000 (A4).
 *  - POST to dynamic endpoints requires ADMIN; all write methods covered (M5).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
@Slf4j
public class SecurityConfig {

    private final JwtProperties jwtProperties;
    private final ResourceLoader resourceLoader;

    /** Cached at startup — shared across requests. */
    private RSAPublicKey publicKey;

    @PostConstruct
    void init() {
        this.publicKey = jwtProperties.hasPublicKeyPem()
                ? loadPublicKeyFromPem(jwtProperties.publicKeyPem())
                : loadPublicKeyFromClasspath(jwtProperties.publicKeyPath());
        log.info("JWT decoder public key loaded (source={})",
                jwtProperties.hasPublicKeyPem() ? "env-var" : "classpath");
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // ── CSRF: disabled — stateless API, no cookies ──────────────────────
                .csrf(AbstractHttpConfigurer::disable)

                // ── Session management: no server-side session ───────────────────────
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // ── HTTP security headers (A5) ───────────────────────────────────────
                .headers(headers -> headers
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                        .contentTypeOptions(Customizer.withDefaults())
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31_536_000))
                        .contentSecurityPolicy(csp ->
                                csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                        .referrerPolicy(ref ->
                                ref.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                )

                // ── CORS (A4) ────────────────────────────────────────────────────────
                .cors(Customizer.withDefaults())   // bean CorsConfigurationSource defined below

                // ── Authorization rules ──────────────────────────────────────────────
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/actuator/health").permitAll()
                        // All mutating HTTP methods require ADMIN (M5)
                        .requestMatchers(HttpMethod.POST, "/api/v1/dynamic/**").hasAuthority("ROLE_ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/dynamic/**").hasAuthority("ROLE_ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/dynamic/**").hasAuthority("ROLE_ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/dynamic/**").hasAuthority("ROLE_ADMIN")
                        .anyRequest().authenticated()
                )

                // ── JWT resource server ──────────────────────────────────────────────
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder())
                                .jwtAuthenticationConverter(jwtAuthenticationConverter())
                        )
                );

        return http.build();
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey).build();

        // C4: validate issuer claim on every incoming token
        OAuth2TokenValidator<Jwt> withIssuer =
                JwtValidators.createDefaultWithIssuer(jwtProperties.issuer());

        // Reject verification tokens used as access tokens
        OAuth2TokenValidator<Jwt> noVerificationTokens = jwt -> {
            if ("email-verification".equals(jwt.getClaimAsString("purpose"))) {
                return OAuth2TokenValidatorResult.failure(new OAuth2Error(
                        "invalid_token",
                        "Verification tokens cannot be used as access tokens",
                        null));
            }
            return OAuth2TokenValidatorResult.success();
        };

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(withIssuer, noVerificationTokens));
        return decoder;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Object rolesObj = jwt.getClaim("roles");
            if (rolesObj == null) return List.of();

            @SuppressWarnings("unchecked")
            List<String> roles = (List<String>) rolesObj;
            Collection<GrantedAuthority> authorities = roles.stream()
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .map(a -> (GrantedAuthority) a)
                    .toList();
            return authorities;
        });
        return converter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public org.springframework.web.cors.CorsConfigurationSource corsConfigurationSource() {
        var config = new org.springframework.web.cors.CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:3000"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        var source = new org.springframework.web.cors.UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    // ── private key-loading helpers ───────────────────────────────────────────

    private RSAPublicKey loadPublicKeyFromPem(String base64Pem) {
        byte[] pemBytes = Base64.getDecoder().decode(base64Pem);
        String pem = new String(pemBytes, StandardCharsets.UTF_8);
        return parsePublicKey(pem);
    }

    private RSAPublicKey loadPublicKeyFromClasspath(String path) {
        try {
            var resource = resourceLoader.getResource(path);
            String pem = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return parsePublicKey(pem);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load RSA public key from classpath: " + path, e);
        }
    }

    private RSAPublicKey parsePublicKey(String pem) {
        String stripped = pem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] keyBytes = Base64.getDecoder().decode(stripped);
        try {
            X509EncodedKeySpec spec = new X509EncodedKeySpec(keyBytes);
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(spec);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse RSA public key", e);
        }
    }
}

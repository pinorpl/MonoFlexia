package com.monoflexia.integration;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for the JWT security filter chain.
 *
 * Covers:
 *  - No token → 401
 *  - Completely invalid token → 401
 *  - Valid token with wrong issuer → 401  (C4: issuer validation)
 *  - Valid token with correct issuer but USER role on ADMIN endpoint → 403
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Testcontainers
@Import(MockMailConfig.class)
class SecurityFilterIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("monoflexia_db")
            .withUsername("monoflexia_user")
            .withPassword("monoflexia_pass");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void accessProtectedEndpoint_withNoToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/dynamic/entities"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accessProtectedEndpoint_withGarbageToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/dynamic/entities")
                        .header("Authorization", "Bearer this.is.not.a.jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accessProtectedEndpoint_withWrongIssuer_returns401() throws Exception {
        // C4: build a token signed with the correct dev key but with wrong issuer
        String token = buildTokenWithIssuer("wrong-issuer", List.of("USER", "ADMIN"));

        mockMvc.perform(get("/api/v1/dynamic/entities")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accessAdminEndpoint_withUserRoleOnly_returns403() throws Exception {
        // Build a valid token with only USER role
        String token = buildTokenWithIssuer("monoflexia", List.of("USER"));

        // POST to dynamic endpoint requires ADMIN
        mockMvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/dynamic/entities")
                        .header("Authorization", "Bearer " + token)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test\",\"description\":\"desc\"}"))
                .andExpect(status().isForbidden());
    }

    // ── helper ────────────────────────────────────────────────────────────────

    /**
     * Creates a signed RS256 JWT using the dev private key from the classpath,
     * with the supplied issuer and roles.
     */
    private String buildTokenWithIssuer(String issuer, List<String> roles) throws Exception {
        RSAPrivateKey privateKey = loadDevPrivateKey();
        RSASSASigner signer = new RSASSASigner(privateKey);

        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(UUID.randomUUID().toString())
                .claim("username", "testuser")
                .claim("email", "testuser@example.com")
                .claim("roles", roles)
                .issuer(issuer)
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(3600)))
                .build();

        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).build(), claims);
        jwt.sign(signer);
        return jwt.serialize();
    }

    private RSAPrivateKey loadDevPrivateKey() throws Exception {
        var resource = new ClassPathResource("keys/private-dev.pem");
        String pem = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String stripped = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] keyBytes = Base64.getDecoder().decode(stripped);
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(spec);
    }
}

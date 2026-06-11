package com.monoflexia.user.infrastructure.security;

import com.monoflexia.infrastructure.config.JwtProperties;
import com.monoflexia.user.domain.User;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.monoflexia.user.domain.exception.InvalidTokenException;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.text.ParseException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

/**
 * Generates RS256-signed JWT tokens.
 *
 * The RSA private key is loaded exactly once at startup (via {@link PostConstruct}) to avoid
 * repeated disk I/O on every token generation. Key resolution order:
 *   1. JWT_PRIVATE_KEY_PEM env var (Base64-encoded PEM) — required in production.
 *   2. {@code jwt.private-key-path} classpath resource — dev only.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtTokenProvider {

    private final JwtProperties jwtProperties;
    private final ResourceLoader resourceLoader;

    private RSASSASigner signer;
    private RSASSAVerifier verifier;

    @PostConstruct
    void init() {
        RSAPrivateKey privateKey = jwtProperties.hasPrivateKeyPem()
                ? loadPrivateKeyFromPem(jwtProperties.privateKeyPem())
                : loadPrivateKeyFromClasspath(jwtProperties.privateKeyPath());
        this.signer = new RSASSASigner(privateKey);

        RSAPublicKey publicKey = jwtProperties.hasPublicKeyPem()
                ? loadPublicKeyFromPem(jwtProperties.publicKeyPem())
                : loadPublicKeyFromClasspath(jwtProperties.publicKeyPath());
        this.verifier = new RSASSAVerifier(publicKey);

        log.info("JWT signer/verifier initialised (source={})",
                jwtProperties.hasPrivateKeyPem() ? "env-var" : "classpath");
    }

    public String generateToken(User user) {
        try {
            Instant now = Instant.now();
            Instant expiry = now.plusSeconds(jwtProperties.expirationHours() * 3600L);

            JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
                    .subject(user.getId().toString())
                    .claim("username", user.getUsername())
                    .claim("email", user.getEmail())
                    .claim("roles", user.getRoles())
                    .issuer(jwtProperties.issuer())
                    .jwtID(UUID.randomUUID().toString())   // jti — unique token id
                    .issueTime(Date.from(now))
                    .expirationTime(Date.from(expiry))
                    .build();

            SignedJWT signedJWT = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).build(),
                    claimsSet
            );
            signedJWT.sign(signer);

            return signedJWT.serialize();

        } catch (JOSEException e) {
            throw new RuntimeException("Failed to generate JWT token", e);
        }
    }

    public String generateVerificationToken(User user) {
        try {
            Instant now = Instant.now();
            Instant expiry = now.plusSeconds(24 * 3600L);

            JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
                    .subject(user.getId().toString())
                    .claim("email", user.getEmail())
                    .claim("purpose", "email-verification")
                    .issuer(jwtProperties.issuer())
                    .jwtID(UUID.randomUUID().toString())
                    .issueTime(Date.from(now))
                    .expirationTime(Date.from(expiry))
                    .build();

            SignedJWT signedJWT = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).build(),
                    claimsSet
            );
            signedJWT.sign(signer);
            return signedJWT.serialize();

        } catch (JOSEException e) {
            throw new RuntimeException("Failed to generate verification token", e);
        }
    }

    /**
     * Validates signature, expiry, and purpose claim of a verification token.
     * Throws {@link InvalidTokenException} for any validation failure.
     */
    public JWTClaimsSet parseVerificationToken(String token) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!jwt.verify(verifier)) {
                throw new InvalidTokenException("Invalid verification token");
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            if (claims.getExpirationTime() == null
                    || claims.getExpirationTime().toInstant().isBefore(Instant.now())) {
                throw new InvalidTokenException("Verification token has expired");
            }
            if (!"email-verification".equals(claims.getStringClaim("purpose"))) {
                throw new InvalidTokenException("Invalid token purpose");
            }
            return claims;
        } catch (ParseException | JOSEException e) {
            throw new InvalidTokenException("Malformed verification token");
        }
    }

    // ── private helpers ───────────────────────────────────────────────────────

    /**
     * Loads the private key from a Base64-encoded PEM string (e.g. from an env var).
     * The value must be the Base64 encoding of the entire PEM file:
     * {@code base64 -w0 private-dev.pem}
     */
    private RSAPrivateKey loadPrivateKeyFromPem(String base64Pem) {
        byte[] pemBytes = Base64.getDecoder().decode(base64Pem);
        String pem = new String(pemBytes, StandardCharsets.UTF_8);
        return parsePrivateKey(pem);
    }

    /** Loads the private key from a classpath resource (development only). */
    private RSAPrivateKey loadPrivateKeyFromClasspath(String path) {
        try {
            var resource = resourceLoader.getResource(path);
            String pem = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return parsePrivateKey(pem);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load RSA private key from classpath: " + path, e);
        }
    }

    private RSAPublicKey loadPublicKeyFromPem(String base64Pem) {
        byte[] pemBytes = Base64.getDecoder().decode(base64Pem);
        return parsePublicKey(new String(pemBytes, StandardCharsets.UTF_8));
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

    private RSAPrivateKey parsePrivateKey(String pem) {
        String stripped = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] keyBytes = Base64.getDecoder().decode(stripped);
        try {
            PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(spec);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse RSA private key", e);
        }
    }
}

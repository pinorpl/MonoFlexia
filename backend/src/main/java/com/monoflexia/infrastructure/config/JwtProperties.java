package com.monoflexia.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Externalised JWT configuration.
 *
 * Key resolution strategy (both private and public):
 *   1. If {@code privateKeyPem} / {@code publicKeyPem} is non-empty (set via JWT_PRIVATE_KEY_PEM /
 *      JWT_PUBLIC_KEY_PEM env vars), that value is used. It must be the Base64-encoded content of
 *      the full PEM file (headers + body), e.g.:
 *          export JWT_PRIVATE_KEY_PEM=$(base64 -w0 src/main/resources/keys/private-dev.pem)
 *   2. Otherwise, the key is loaded from the classpath path in {@code privateKeyPath} /
 *      {@code publicKeyPath}. This path is only appropriate for local development.
 *
 * IMPORTANT: never place real RSA private keys inside the JAR. The {@code keys/private-dev.pem}
 * file shipped with the source is for local development only.
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(

        /** Classpath (or file:) path to the RSA private key PEM — dev fallback only. */
        String privateKeyPath,

        /** Classpath (or file:) path to the RSA public key PEM — dev fallback only. */
        String publicKeyPath,

        /**
         * Base64-encoded full PEM file content for the private key.
         * When set, overrides {@code privateKeyPath}. Pass via JWT_PRIVATE_KEY_PEM env var.
         */
        @DefaultValue("") String privateKeyPem,

        /**
         * Base64-encoded full PEM file content for the public key.
         * When set, overrides {@code publicKeyPath}. Pass via JWT_PUBLIC_KEY_PEM env var.
         */
        @DefaultValue("") String publicKeyPem,

        /** Token lifetime in hours. */
        int expirationHours,

        /** Value of the {@code iss} JWT claim — validated on every incoming token. */
        String issuer
) {
    /** Returns true when the private key has been supplied via environment variable. */
    public boolean hasPrivateKeyPem() {
        return privateKeyPem != null && !privateKeyPem.isBlank();
    }

    /** Returns true when the public key has been supplied via environment variable. */
    public boolean hasPublicKeyPem() {
        return publicKeyPem != null && !publicKeyPem.isBlank();
    }
}

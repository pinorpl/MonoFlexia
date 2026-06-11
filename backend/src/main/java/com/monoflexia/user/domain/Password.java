package com.monoflexia.user.domain;

/**
 * Value object representing a raw (plain-text) or pre-validated password.
 */
public record Password(String rawValue, boolean alreadyHashed) {

    /** Compact constructor — validates raw passwords only. */
    public Password {
        if (!alreadyHashed && (rawValue == null || rawValue.length() < 8)) {
            throw new IllegalArgumentException("Password must be at least 8 characters long");
        }
    }

    /** Factory for a plain-text password (will be validated). */
    public static Password ofRaw(String raw) {
        return new Password(raw, false);
    }

    /** Factory for an already-hashed value (skips length check). */
    public static Password ofHash(String hash) {
        return new Password(hash, true);
    }
}

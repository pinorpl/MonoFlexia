package com.monoflexia.user.domain.event;

import java.util.UUID;

/**
 * Published after a new user is persisted.
 * Consumed by {@code EmailEventListener} once the transaction commits.
 */
public record UserRegisteredEvent(UUID userId, String email, String username, String verificationUrl) {}

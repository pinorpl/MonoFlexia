package com.monoflexia.user.domain;

import java.util.Optional;
import java.util.UUID;

/**
 * Port (domain interface) for User persistence.
 * No Spring annotations — keeps the domain layer framework-free.
 */
public interface UserRepository {

    User save(User user);

    Optional<User> findById(UUID id);

    Optional<User> findByEmail(String email);

    Optional<User> findByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);
}

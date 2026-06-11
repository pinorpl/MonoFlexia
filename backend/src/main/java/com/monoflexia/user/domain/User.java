package com.monoflexia.user.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * User aggregate root.
 *
 * Note: @Data is intentionally NOT used on JPA entities.
 *  - @EqualsAndHashCode(onlyExplicitlyIncluded = true) avoids Hibernate pitfalls with
 *    proxy objects and null IDs before first persist.
 *  - passwordHash is excluded from @ToString to prevent hash leakage in logs.
 *
 * Default role is USER only — ADMIN must be granted explicitly (C2).
 */
@Entity
@Table(name = "users", schema = "user_service")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "passwordHash")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "uuid")
    @EqualsAndHashCode.Include
    private UUID id;

    @Column(name = "username", nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    /** BCrypt hash — never exposed in toString() or API responses. */
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    /**
     * User roles stored as JSONB.
     * Default is ["USER"] only — ADMIN must be granted separately (C2).
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "roles", columnDefinition = "jsonb")
    @Builder.Default
    private List<String> roles = new ArrayList<>(List.of("USER"));

    /** Open map for future per-user metadata (avatar URL, locale, etc.). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "properties", columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> properties = new HashMap<>();

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private boolean enabled = false;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

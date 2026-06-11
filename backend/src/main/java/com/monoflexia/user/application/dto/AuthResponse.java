package com.monoflexia.user.application.dto;

import java.util.List;

public record AuthResponse(
        String token,
        String tokenType,
        String userId,
        String username,
        String email,
        List<String> roles
) {
    public AuthResponse(String token, String userId, String username, String email, List<String> roles) {
        this(token, "Bearer", userId, username, email, roles);
    }
}

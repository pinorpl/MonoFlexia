package com.monoflexia.user.application.dto;

import com.monoflexia.user.infrastructure.web.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
        String username,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        String email,

        // M2: strong password policy — min 8 chars + uppercase + digit + special char
        @NotBlank(message = "Password is required")
        @StrongPassword
        String password
) {}

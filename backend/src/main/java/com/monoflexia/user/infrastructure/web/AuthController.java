package com.monoflexia.user.infrastructure.web;

import com.monoflexia.infrastructure.ratelimit.RateLimitService;
import com.monoflexia.user.application.AuthService;
import com.monoflexia.user.application.dto.AuthResponse;
import com.monoflexia.user.application.dto.LoginRequest;
import com.monoflexia.user.application.dto.RegisterRequest;
import com.monoflexia.user.application.dto.RegisterResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Authentication", description = "Register, login and email verification endpoints")
public class AuthController {

    private final AuthService authService;
    private final RateLimitService rateLimitService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new user",
               description = "Creates a new account and sends a verification email. Rate-limited to 10 requests per 10 minutes per IP.")
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request,
                                     HttpServletRequest httpRequest) {
        rateLimitService.checkRegisterLimit(httpRequest);
        return authService.register(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Login",
               description = "Authenticates a verified user and returns a JWT token. Rate-limited to 5 requests per minute per IP.")
    public AuthResponse login(@Valid @RequestBody LoginRequest request,
                              HttpServletRequest httpRequest) {
        rateLimitService.checkLoginLimit(httpRequest);
        AuthResponse response = authService.login(request);
        log.info("AUTH_LOGIN_SUCCESS userId={}", response.userId());
        return response;
    }

    @GetMapping("/verify")
    @Operation(summary = "Verify email address",
               description = "Activates a user account using the token sent by email. Public endpoint. Rate-limited to 10 requests per minute per IP.")
    public RegisterResponse verifyEmail(@RequestParam String token,
                                        HttpServletRequest httpRequest) {
        rateLimitService.checkVerifyLimit(httpRequest);
        authService.verifyEmail(token);
        return new RegisterResponse("Email verified successfully. You can now log in.");
    }
}

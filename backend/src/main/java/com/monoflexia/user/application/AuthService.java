package com.monoflexia.user.application;

import com.monoflexia.user.application.dto.AuthResponse;
import com.monoflexia.user.application.dto.LoginRequest;
import com.monoflexia.user.application.dto.RegisterRequest;
import com.monoflexia.user.application.dto.RegisterResponse;
import com.monoflexia.user.domain.User;
import com.monoflexia.user.domain.UserRepository;
import com.monoflexia.user.domain.event.UserRegisteredEvent;
import com.monoflexia.user.domain.exception.AccountNotVerifiedException;
import com.monoflexia.user.domain.exception.InvalidCredentialsException;
import com.monoflexia.user.domain.exception.InvalidTokenException;
import com.monoflexia.user.domain.exception.UserAlreadyExistsException;
import com.monoflexia.user.infrastructure.security.JwtTokenProvider;
import com.nimbusds.jwt.JWTClaimsSet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())
                || userRepository.existsByUsername(request.username())) {
            throw new UserAlreadyExistsException(
                    "Registration failed. Please try different credentials.");
        }

        User user = User.builder()
                .username(request.username())
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .enabled(false)
                .build();

        User saved = userRepository.save(user);

        String verificationToken = jwtTokenProvider.generateVerificationToken(saved);
        String verificationUrl = baseUrl + "/api/v1/auth/verify?token=" + verificationToken;

        // Publish event — email is sent after the transaction commits (EmailEventListener)
        eventPublisher.publishEvent(
                new UserRegisteredEvent(saved.getId(), saved.getEmail(), saved.getUsername(), verificationUrl));

        log.info("AUTH_REGISTER userId={} username={}", saved.getId(), saved.getUsername());
        return new RegisterResponse(
                "Registration successful. Please check your email to verify your account.");
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseGet(() -> {
                    passwordEncoder.encode("dummy-to-waste-time");
                    throw new InvalidCredentialsException();
                });

        // Always run BCrypt to keep constant-time response regardless of enabled state
        boolean passwordOk = passwordEncoder.matches(request.password(), user.getPasswordHash());

        if (!user.isEnabled()) {
            log.warn("AUTH_LOGIN_UNVERIFIED userId={}", user.getId());
            throw new AccountNotVerifiedException();
        }

        if (!passwordOk) {
            log.warn("AUTH_LOGIN_FAILURE userId={}", user.getId());
            throw new InvalidCredentialsException();
        }

        String token = jwtTokenProvider.generateToken(user);
        log.info("AUTH_LOGIN_SUCCESS userId={}", user.getId());
        return new AuthResponse(
                token,
                user.getId().toString(),
                user.getUsername(),
                user.getEmail(),
                user.getRoles()
        );
    }

    @Transactional
    public void verifyEmail(String token) {
        JWTClaimsSet claims;
        try {
            claims = jwtTokenProvider.parseVerificationToken(token);
        } catch (InvalidTokenException e) {
            throw e;
        }

        UUID userId;
        try {
            userId = UUID.fromString(claims.getSubject());
        } catch (IllegalArgumentException e) {
            throw new InvalidTokenException("Invalid token subject");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidTokenException("User not found for this token"));

        if (user.isEnabled()) {
            log.info("AUTH_VERIFY_ALREADY_ACTIVE userId={}", userId);
            return;
        }

        user.setEnabled(true);
        userRepository.save(user);
        log.info("AUTH_VERIFY_SUCCESS userId={}", userId);
    }
}

package com.monoflexia.user;

import com.monoflexia.user.application.AuthService;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private AuthService authService;

    private User enabledUser;
    private User disabledUser;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authService, "baseUrl", "http://localhost:8080");

        enabledUser = User.builder()
                .id(UUID.randomUUID())
                .username("testuser")
                .email("test@example.com")
                .passwordHash("$2a$10$hashedpassword")
                .roles(List.of("USER"))
                .enabled(true)
                .build();

        disabledUser = User.builder()
                .id(UUID.randomUUID())
                .username("unverified")
                .email("unverified@example.com")
                .passwordHash("$2a$10$hashedpassword")
                .roles(List.of("USER"))
                .enabled(false)
                .build();
    }

    @Test
    void register_success_publishesEvent_withUserDisabled() {
        RegisterRequest request = new RegisterRequest("testuser", "test@example.com", "P@ssword1!");

        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(userRepository.existsByUsername(request.username())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("$2a$10$hashedpassword");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        when(userRepository.save(userCaptor.capture())).thenReturn(disabledUser);
        when(jwtTokenProvider.generateVerificationToken(any(User.class))).thenReturn("verification-token");

        RegisterResponse response = authService.register(request);

        assertThat(response.message()).containsIgnoringCase("verif");
        // User must be created with enabled=false
        assertThat(userCaptor.getValue().isEnabled()).isFalse();
        // Event must be published (email sending is decoupled to EmailEventListener)
        ArgumentCaptor<UserRegisteredEvent> eventCaptor = ArgumentCaptor.forClass(UserRegisteredEvent.class);
        verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().verificationUrl()).contains("verification-token");
        // No access token issued at registration
        verify(jwtTokenProvider, never()).generateToken(any());
    }

    @Test
    void register_throwsGenericMessageWhenEmailExists() {
        RegisterRequest request = new RegisterRequest("testuser", "test@example.com", "P@ssword1!");
        when(userRepository.existsByEmail(request.email())).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(UserAlreadyExistsException.class)
                .hasMessage("Registration failed. Please try different credentials.")
                .hasMessageNotContaining("test@example.com");

        verify(userRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void register_throwsGenericMessageWhenUsernameExists() {
        RegisterRequest request = new RegisterRequest("testuser", "test@example.com", "P@ssword1!");
        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(userRepository.existsByUsername(request.username())).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(UserAlreadyExistsException.class)
                .hasMessage("Registration failed. Please try different credentials.")
                .hasMessageNotContaining("testuser");

        verify(userRepository, never()).save(any());
    }

    @Test
    void login_success_whenUserVerified() {
        LoginRequest request = new LoginRequest("test@example.com", "P@ssword1!");

        when(userRepository.findByEmail(request.email())).thenReturn(Optional.of(enabledUser));
        when(passwordEncoder.matches(request.password(), enabledUser.getPasswordHash())).thenReturn(true);
        when(jwtTokenProvider.generateToken(enabledUser)).thenReturn("jwt-token");

        AuthResponse response = authService.login(request);

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.email()).isEqualTo("test@example.com");
    }

    @Test
    void login_throwsAccountNotVerified_whenUserNotEnabled() {
        LoginRequest request = new LoginRequest("unverified@example.com", "P@ssword1!");

        when(userRepository.findByEmail(request.email())).thenReturn(Optional.of(disabledUser));
        // BCrypt always runs (constant-time) even for unverified users
        when(passwordEncoder.matches(request.password(), disabledUser.getPasswordHash())).thenReturn(true);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(AccountNotVerifiedException.class)
                .hasMessageContaining("not verified");

        verify(jwtTokenProvider, never()).generateToken(any());
    }

    @Test
    void login_throwsWhenUserNotFound() {
        LoginRequest request = new LoginRequest("notfound@example.com", "P@ssword1!");
        when(userRepository.findByEmail(request.email())).thenReturn(Optional.empty());
        when(passwordEncoder.encode(any())).thenReturn("dummy");

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void login_throwsWhenPasswordWrong() {
        LoginRequest request = new LoginRequest("test@example.com", "wrongpassword");
        when(userRepository.findByEmail(request.email())).thenReturn(Optional.of(enabledUser));
        when(passwordEncoder.matches(request.password(), enabledUser.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void verifyEmail_activatesUser_whenTokenValid() {
        UUID userId = disabledUser.getId();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(userId.toString())
                .claim("purpose", "email-verification")
                .expirationTime(new Date(System.currentTimeMillis() + 86_400_000L))
                .build();

        when(jwtTokenProvider.parseVerificationToken("valid-token")).thenReturn(claims);
        when(userRepository.findById(userId)).thenReturn(Optional.of(disabledUser));

        authService.verifyEmail("valid-token");

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().isEnabled()).isTrue();
    }

    @Test
    void verifyEmail_throwsInvalidToken_whenTokenInvalid() {
        when(jwtTokenProvider.parseVerificationToken("bad-token"))
                .thenThrow(new InvalidTokenException("Malformed verification token"));

        assertThatThrownBy(() -> authService.verifyEmail("bad-token"))
                .isInstanceOf(InvalidTokenException.class);
    }
}

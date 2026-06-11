package com.monoflexia.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.monoflexia.user.application.dto.AuthResponse;
import com.monoflexia.user.application.dto.LoginRequest;
import com.monoflexia.user.application.dto.RegisterRequest;
import com.monoflexia.user.application.dto.RegisterResponse;
import com.monoflexia.user.infrastructure.persistence.UserJpaRepository;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Testcontainers
class AuthControllerIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("monoflexia_db")
            .withUsername("monoflexia_user")
            .withPassword("monoflexia_pass");

    // GreenMail SMTP on a fixed test port (3025 for SMTP)
    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication())
            .withPerMethodLifecycle(false);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.mail.host", () -> "localhost");
        registry.add("spring.mail.port", () -> ServerSetupTest.SMTP.getPort());
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userJpaRepository;

    // ── Registration ─────────────────────────────────────────────────────────

    @Test
    void register_returns201_andSendsVerificationEmail() throws Exception {
        RegisterRequest request = new RegisterRequest(
                "integrationuser", "integration@example.com", "S3cur3P@ss!");

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andReturn();

        RegisterResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(), RegisterResponse.class);
        assertThat(response.message()).containsIgnoringCase("verify");

        // GreenMail must have received exactly one email
        greenMail.waitForIncomingEmail(5000, 1);
        MimeMessage[] received = greenMail.getReceivedMessages();
        assertThat(received).hasSize(1);
        assertThat(received[0].getAllRecipients()[0].toString())
                .isEqualTo("integration@example.com");
        String body = (String) received[0].getContent();
        assertThat(body).contains("/api/v1/auth/verify?token=");
    }

    @Test
    void register_conflictOnDuplicateEmail() throws Exception {
        RegisterRequest first  = new RegisterRequest("userA", "dupmail@example.com", "S3cur3P@ss!");
        RegisterRequest second = new RegisterRequest("userB", "dupmail@example.com", "S3cur3P@ss!");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(first)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(second)))
                .andExpect(status().isConflict());
    }

    @Test
    void register_validationFailsOnWeakPassword() throws Exception {
        RegisterRequest request = new RegisterRequest("user1", "weak@example.com", "onlylowercase");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_validationFailsOnPasswordWithNoSpecialChar() throws Exception {
        RegisterRequest request = new RegisterRequest("user2", "nospec@example.com", "NoSpecial1");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // ── Unverified login ──────────────────────────────────────────────────────

    @Test
    void login_returns403_whenUserNotVerified() throws Exception {
        RegisterRequest register = new RegisterRequest("notverified", "notverified@example.com", "S3cur3P@ss!");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated());

        LoginRequest login = new LoginRequest("notverified@example.com", "S3cur3P@ss!");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Account not verified. Please check your email."));
    }

    @Test
    void login_returns401_withWrongPassword_whenVerified() throws Exception {
        // Register + enable via JPA so we can test bad-password path
        RegisterRequest register = new RegisterRequest("badpwduser", "badpwd@example.com", "S3cur3P@ss!");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated());

        userJpaRepository.findByEmail("badpwd@example.com").ifPresent(u -> {
            u.setEnabled(true);
            userJpaRepository.save(u);
        });

        LoginRequest login = new LoginRequest("badpwd@example.com", "wrongpassword");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isUnauthorized());
    }

    // ── Full verification flow ────────────────────────────────────────────────

    @Test
    void fullVerificationFlow_registerVerifyLogin() throws Exception {
        String email    = "flowuser@example.com";
        String username = "flowuser";
        String password = "S3cur3P@ss!";

        // 1. Register — 201, no token
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RegisterRequest(username, email, password))))
                .andExpect(status().isCreated());

        // 2. Login before verification — 403
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isForbidden());

        // 3. Extract token from verification email
        greenMail.waitForIncomingEmail(5000, 1);
        MimeMessage[] messages = greenMail.getReceivedMessages();
        String body = (String) messages[messages.length - 1].getContent();
        String token = extractVerificationToken(body);
        assertThat(token).isNotBlank();

        // 4. Verify email — 200
        mockMvc.perform(get("/api/v1/auth/verify")
                        .param("token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        // 5. Login after verification — 200, access token present
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        AuthResponse auth = objectMapper.readValue(
                loginResult.getResponse().getContentAsString(), AuthResponse.class);
        assertThat(auth.token()).isNotBlank();
        assertThat(auth.email()).isEqualTo(email);
    }

    @Test
    void verify_returns400_withInvalidToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/verify")
                        .param("token", "this.is.not.a.valid.token"))
                .andExpect(status().isBadRequest());
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private static String extractVerificationToken(String emailBody) {
        Pattern pattern = Pattern.compile("/api/v1/auth/verify\\?token=([\\w.\\-]+)");
        Matcher matcher = pattern.matcher(emailBody);
        if (matcher.find()) {
            return matcher.group(1);
        }
        throw new AssertionError("No verification token found in email body:\n" + emailBody);
    }
}

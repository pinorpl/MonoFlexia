package com.monoflexia.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.monoflexia.user.application.dto.AuthResponse;
import com.monoflexia.user.application.dto.LoginRequest;
import com.monoflexia.user.application.dto.RegisterRequest;
import com.monoflexia.user.infrastructure.persistence.UserJpaRepository;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test helper that registers a user, promotes them to ADMIN in the database,
 * and re-authenticates to obtain a token that includes the ADMIN role.
 *
 * Needed because C2 changed the default role to USER only. Integration tests
 * that exercise ADMIN-protected endpoints must explicitly promote the test user.
 */
class TestAdminHelper {

    private TestAdminHelper() {}

    /**
     * Registers a new unique user, promotes them to ADMIN via the JPA repository,
     * then re-logs in to get a fresh JWT that includes the ADMIN role.
     *
     * @return a JWT token with roles ["USER", "ADMIN"]
     */
    static String registerAndPromoteToAdmin(MockMvc mockMvc,
                                            ObjectMapper objectMapper,
                                            UserJpaRepository userJpaRepository,
                                            String usernamePrefix) throws Exception {
        long nano = System.nanoTime();
        String username = usernamePrefix + "_" + nano;
        String email    = usernamePrefix + "_" + nano + "@example.com";
        String password = "Adm!nP@ss1";

        // 1. Register — gets USER role
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RegisterRequest(username, email, password))))
                .andExpect(status().isCreated());

        // 2. Enable + promote to ADMIN directly via JPA (bypasses business rules — test only)
        userJpaRepository.findByEmail(email).ifPresent(user -> {
            user.setEnabled(true);
            user.setRoles(List.of("USER", "ADMIN"));
            userJpaRepository.save(user);
        });

        // 3. Re-login to obtain token with updated roles
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();

        AuthResponse auth = objectMapper.readValue(
                loginResult.getResponse().getContentAsString(), AuthResponse.class);
        return auth.token();
    }
}

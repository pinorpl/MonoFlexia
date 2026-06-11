package com.monoflexia.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.monoflexia.dynamic.application.dto.CreateAttributeRequest;
import com.monoflexia.dynamic.application.dto.CreateEntityRequest;
import com.monoflexia.dynamic.domain.AttributeDefinition;
import com.monoflexia.user.infrastructure.persistence.UserJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Testcontainers
@Import(MockMailConfig.class)
class DynamicEntityIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("monoflexia_db")
            .withUsername("monoflexia_user")
            .withPassword("monoflexia_pass");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userJpaRepository;

    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        // C2: register user gets USER role only; helper promotes to ADMIN and re-logs in
        adminToken = TestAdminHelper.registerAndPromoteToAdmin(
                mockMvc, objectMapper, userJpaRepository, "adminentity");
    }

    @Test
    void createEntity_andRetrieveIt() throws Exception {
        CreateEntityRequest request = new CreateEntityRequest("Article_" + System.nanoTime(), "Article entity");

        MvcResult createResult = mockMvc.perform(post("/api/v1/dynamic/entities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(request.name()))
                .andReturn();

        String entityId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asText();

        mockMvc.perform(get("/api/v1/dynamic/entities/" + entityId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(entityId));
    }

    @Test
    void getAll_returnsEntities() throws Exception {
        CreateEntityRequest request = new CreateEntityRequest("Product_" + System.nanoTime(), "Product entity");
        mockMvc.perform(post("/api/v1/dynamic/entities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/dynamic/entities")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void addAttribute_toEntity() throws Exception {
        CreateEntityRequest entityRequest = new CreateEntityRequest("Event_" + System.nanoTime(), "Event");
        MvcResult createResult = mockMvc.perform(post("/api/v1/dynamic/entities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(entityRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        String entityId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asText();

        CreateAttributeRequest attrRequest = new CreateAttributeRequest(
                "title", AttributeDefinition.DataType.STRING, true);

        mockMvc.perform(post("/api/v1/dynamic/entities/" + entityId + "/attributes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(attrRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attributeName").value("title"))
                .andExpect(jsonPath("$.dataType").value("STRING"))
                .andExpect(jsonPath("$.required").value(true));
    }

    @Test
    void createEntity_requiresAuthentication() throws Exception {
        CreateEntityRequest request = new CreateEntityRequest("Unauthenticated", "Should fail");

        mockMvc.perform(post("/api/v1/dynamic/entities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }
}

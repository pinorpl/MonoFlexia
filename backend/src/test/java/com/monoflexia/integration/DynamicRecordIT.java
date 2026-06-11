package com.monoflexia.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.monoflexia.dynamic.application.dto.CreateAttributeRequest;
import com.monoflexia.dynamic.application.dto.CreateEntityRequest;
import com.monoflexia.dynamic.application.dto.CreateRecordRequest;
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

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Testcontainers
@Import(MockMailConfig.class)
class DynamicRecordIT {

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
    private String entityId;

    @BeforeEach
    void setUp() throws Exception {
        // C2: register → promote to ADMIN → re-login for token with ADMIN role
        adminToken = TestAdminHelper.registerAndPromoteToAdmin(
                mockMvc, objectMapper, userJpaRepository, "adminrec");

        // Create entity with required "title" attribute
        long nano = System.nanoTime();
        CreateEntityRequest entityRequest = new CreateEntityRequest("Post_" + nano, "Post entity");
        MvcResult entityResult = mockMvc.perform(post("/api/v1/dynamic/entities")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(entityRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        entityId = objectMapper.readTree(entityResult.getResponse().getContentAsString())
                .get("id").asText();

        CreateAttributeRequest attrRequest = new CreateAttributeRequest(
                "title", AttributeDefinition.DataType.STRING, true);
        mockMvc.perform(post("/api/v1/dynamic/entities/" + entityId + "/attributes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(attrRequest)))
                .andExpect(status().isCreated());
    }

    @Test
    void createRecord_andRetrieveIt() throws Exception {
        CreateRecordRequest request = new CreateRecordRequest(null, Map.of("title", "My First Post"));

        MvcResult createResult = mockMvc.perform(post("/api/v1/dynamic/records/" + entityId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entityId").value(entityId))
                .andExpect(jsonPath("$.properties.title").value("My First Post"))
                .andReturn();

        String recordId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asText();

        mockMvc.perform(get("/api/v1/dynamic/records/" + entityId + "/" + recordId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(recordId));
    }

    @Test
    void listRecords_returnsPaginatedContent() throws Exception {
        CreateRecordRequest r1 = new CreateRecordRequest(null, Map.of("title", "Post One"));
        CreateRecordRequest r2 = new CreateRecordRequest(null, Map.of("title", "Post Two"));

        mockMvc.perform(post("/api/v1/dynamic/records/" + entityId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/dynamic/records/" + entityId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r2)))
                .andExpect(status().isCreated());

        // A6: response is a Spring Page — check $.content array and $.totalElements
        mockMvc.perform(get("/api/v1/dynamic/records/" + entityId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void createRecord_failsWhenRequiredPropertyMissing() throws Exception {
        CreateRecordRequest request = new CreateRecordRequest(null, Map.of());

        mockMvc.perform(post("/api/v1/dynamic/records/" + entityId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void createRecord_failsWhenUndeclaredPropertySent() throws Exception {
        // M4: "unknown_field" is not in the schema
        CreateRecordRequest request = new CreateRecordRequest(null,
                Map.of("title", "Valid", "unknown_field", "surprise"));

        mockMvc.perform(post("/api/v1/dynamic/records/" + entityId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void createRecord_requiresAuth() throws Exception {
        CreateRecordRequest request = new CreateRecordRequest(null, Map.of("title", "Unauthorized"));

        mockMvc.perform(post("/api/v1/dynamic/records/" + entityId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }
}

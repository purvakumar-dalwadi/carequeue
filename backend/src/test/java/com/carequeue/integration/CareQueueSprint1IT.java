package com.carequeue.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.carequeue.entity.Role;
import com.carequeue.entity.RoleName;
import com.carequeue.repository.RoleRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class CareQueueSprint1IT {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("carequeue_test")
            .withUsername("carequeue")
            .withPassword("carequeue");

    @DynamicPropertySource
    static void configureDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RoleRepository roleRepository;

    @BeforeEach
    void seedRoles() {
        for (RoleName name : RoleName.values()) {
            roleRepository.findByName(name).orElseGet(() -> {
                Role role = new Role();
                role.setName(name);
                return roleRepository.save(role);
            });
        }
    }

    @Test
    void registerRefreshRotateReplayRevokeAndClinicRbacFlow() throws Exception {
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Test Patient",
                                  "email": "patient.it@carequeue.local",
                                  "phone": "9876543210",
                                  "password": "Password@123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.roles[0]").value("PATIENT"))
                .andReturn();

        Cookie refreshCookie = regResult.getResponse().getCookie("cq_refresh_token");
        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String patientJwt = regJson.get("accessToken").asText();

        mockMvc.perform(put("/api/v1/clinic")
                        .header("Authorization", "Bearer " + patientJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Hacked Clinic",
                                  "timezone": "Asia/Kolkata",
                                  "workingHoursJson": "{\\\"mon_sat\\\":\\\"09:00-20:00\\\"}",
                                  "slotHoldDurationMinutes": 10,
                                  "earlyCheckInMinutes": 30,
                                  "lateCheckInGraceMinutes": 15,
                                  "defaultMaxWalkInsPerDay": 20,
                                  "onlinePaymentEnabled": true,
                                  "payAtClinicEnabled": true,
                                  "cancellationCutoffHours": 2,
                                  "walkInAgingThresholdMinutes": 30
                                }
                                """))
                .andExpect(status().isForbidden());

        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isOk())
                .andReturn();
        Cookie rotatedCookie = refreshResult.getResponse().getCookie("cq_refresh_token");

        mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/logout").cookie(rotatedCookie))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/clinic"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }
}

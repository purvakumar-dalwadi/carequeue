package com.carequeue.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.carequeue.entity.AccountStatus;
import com.carequeue.entity.Role;
import com.carequeue.entity.RoleName;
import com.carequeue.entity.User;
import com.carequeue.repository.RoleRepository;
import com.carequeue.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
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
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String adminJwt;

    @BeforeEach
    void seedRolesAndAdmin() throws Exception {
        for (RoleName name : RoleName.values()) {
            roleRepository.findByName(name).orElseGet(() -> {
                Role role = new Role();
                role.setName(name);
                return roleRepository.save(role);
            });
        }

        if (!userRepository.existsByEmailIgnoreCase("admin.it@carequeue.local")) {
            Role adminRole = roleRepository.findByName(RoleName.ADMIN).orElseThrow();
            User admin = new User();
            admin.setFullName("IT Admin");
            admin.setEmail("admin.it@carequeue.local");
            admin.setPasswordHash(passwordEncoder.encode("AdminPass@123"));
            admin.setAccountStatus(AccountStatus.ACTIVE);
            admin.setRoles(Set.of(adminRole));
            userRepository.save(admin);
        }

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "admin.it@carequeue.local",
                                  "password": "AdminPass@123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        adminJwt = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("accessToken").asText();
    }

    @Test
    void registerLoginRefreshRotationAndReplayRevocation() throws Exception {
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

        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isOk())
                .andReturn();
        Cookie rotatedCookie = refreshResult.getResponse().getCookie("cq_refresh_token");

        // Replay of already-rotated token revokes entire family
        mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        // Even the rotated successor is now revoked
        mockMvc.perform(post("/api/v1/auth/refresh").cookie(rotatedCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    @Test
    void concurrentRefreshRotationProducesExactlyOneValidSuccessor() throws Exception {
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Concurrent Patient",
                                  "email": "concurrent.it@carequeue.local",
                                  "password": "Password@123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        Cookie refreshCookie = regResult.getResponse().getCookie("cq_refresh_token");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            tasks.add(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            });
        }

        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> task : tasks) {
            futures.add(pool.submit(task));
        }
        ready.await();
        start.countDown();

        int okCount = 0;
        int unauthCount = 0;
        for (Future<Integer> future : futures) {
            int statusCode = future.get();
            if (statusCode == 200) okCount++;
            else if (statusCode == 401) unauthCount++;
        }
        pool.shutdown();

        assertEquals(1, okCount, "Exactly one concurrent refresh must succeed");
        assertEquals(1, unauthCount, "The losing concurrent refresh must fail with 401");
    }

    @Test
    void sessionListingOwnRevokeForeignDeniedAndLogoutAll() throws Exception {
        MvcResult userARes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Session User A",
                                  "email": "session.a@carequeue.local",
                                  "password": "Password@123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String jwtA = objectMapper.readTree(userARes.getResponse().getContentAsString()).get("accessToken").asText();
        Cookie cookieA1 = userARes.getResponse().getCookie("cq_refresh_token");

        MvcResult userALogin2 = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "session.a@carequeue.local",
                                  "password": "Password@123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookieA2 = userALogin2.getResponse().getCookie("cq_refresh_token");

        MvcResult userBRes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Session User B",
                                  "email": "session.b@carequeue.local",
                                  "password": "Password@123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String jwtB = objectMapper.readTree(userBRes.getResponse().getContentAsString()).get("accessToken").asText();

        MvcResult sessionsRes = mockMvc.perform(get("/api/v1/auth/sessions")
                        .header("Authorization", "Bearer " + jwtA)
                        .cookie(cookieA2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andReturn();
        JsonNode sessionsJson = objectMapper.readTree(sessionsRes.getResponse().getContentAsString());
        String firstSessionId = sessionsJson.get(0).get("id").asText();

        // User B cannot revoke User A's session
        mockMvc.perform(delete("/api/v1/auth/sessions/" + firstSessionId)
                        .header("Authorization", "Bearer " + jwtB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));

        // User A revokes one session
        mockMvc.perform(delete("/api/v1/auth/sessions/" + firstSessionId)
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isNoContent());

        // User A calls logout-all
        mockMvc.perform(post("/api/v1/auth/logout-all")
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh").cookie(cookieA1))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/refresh").cookie(cookieA2))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminStaffCreationRoleUpdateAndSuspension() throws Exception {
        MvcResult createRes = mockMvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Desk Receptionist",
                                  "email": "reception.it@carequeue.local",
                                  "phone": "9876500001",
                                  "password": "StaffPass@123",
                                  "roles": ["RECEPTIONIST"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0]").value("RECEPTIONIST"))
                .andReturn();
        String staffId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(put("/api/v1/admin/users/" + staffId + "/roles")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\": [\"DOCTOR\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("DOCTOR"));

        MvcResult staffLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "reception.it@carequeue.local",
                                  "password": "StaffPass@123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        Cookie staffCookie = staffLogin.getResponse().getCookie("cq_refresh_token");

        mockMvc.perform(patch("/api/v1/admin/users/" + staffId + "/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"SUSPENDED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "reception.it@carequeue.local",
                                  "password": "StaffPass@123"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/v1/auth/refresh").cookie(staffCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    @Test
    void clinicPatchAndRbacErrorEnvelopes() throws Exception {
        // Unauthenticated GET /admin/users & PUT /clinic -> 401 UNAUTHENTICATED §10.4
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        mockMvc.perform(put("/api/v1/clinic")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        // Patient PATCH -> 403 FORBIDDEN §10.4
        MvcResult patientReg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Clinic Rbac Patient",
                                  "email": "clinic.rbac@carequeue.local",
                                  "password": "Password@123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String patientJwt = objectMapper.readTree(patientReg.getResponse().getContentAsString()).get("accessToken").asText();

        mockMvc.perform(patch("/api/v1/clinic")
                        .header("Authorization", "Bearer " + patientJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"walkInAgingThresholdMinutes\": 45}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        // Invalid timezone & out-of-range aging -> 400 VALIDATION_FAILED §10.4
        mockMvc.perform(patch("/api/v1/clinic")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timezone\": \"Mars/Phobos\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

        mockMvc.perform(patch("/api/v1/clinic")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"walkInAgingThresholdMinutes\": 300}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

        // Admin PATCH merges partial fields without clobbering omitted keys -> 200 OK
        mockMvc.perform(patch("/api/v1/clinic")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"walkInAgingThresholdMinutes\": 45, \"slotHoldDurationMinutes\": 12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.walkInAgingThresholdMinutes").value(45))
                .andExpect(jsonPath("$.slotHoldDurationMinutes").value(12));

        mockMvc.perform(get("/api/v1/clinic"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walkInAgingThresholdMinutes").value(45))
                .andExpect(jsonPath("$.slotHoldDurationMinutes").value(12));
    }
}

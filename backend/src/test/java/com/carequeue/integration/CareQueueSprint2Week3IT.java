package com.carequeue.integration;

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
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Set;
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
class CareQueueSprint2Week3IT {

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
    private String patientJwt;

    @BeforeEach
    void seedUsers() throws Exception {
        for (RoleName name : RoleName.values()) {
            roleRepository.findByName(name).orElseGet(() -> {
                Role role = new Role();
                role.setName(name);
                return roleRepository.save(role);
            });
        }

        if (!userRepository.existsByEmailIgnoreCase("admin.s2w3@carequeue.local")) {
            Role adminRole = roleRepository.findByName(RoleName.ADMIN).orElseThrow();
            User admin = new User();
            admin.setFullName("S2W3 Admin");
            admin.setEmail("admin.s2w3@carequeue.local");
            admin.setPasswordHash(passwordEncoder.encode("AdminPass@123"));
            admin.setAccountStatus(AccountStatus.ACTIVE);
            admin.setRoles(Set.of(adminRole));
            userRepository.save(admin);
        }

        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "admin.s2w3@carequeue.local",
                                  "password": "AdminPass@123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        adminJwt = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("accessToken").asText();

        if (!userRepository.existsByEmailIgnoreCase("patient.s2w3@carequeue.local")) {
            MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "fullName": "S2W3 Patient",
                                      "email": "patient.s2w3@carequeue.local",
                                      "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            patientJwt = objectMapper.readTree(reg.getResponse().getContentAsString()).get("accessToken").asText();
        } else {
            MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "email": "patient.s2w3@carequeue.local",
                                      "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andReturn();
            patientJwt = objectMapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();
        }
    }

    @Test
    void specialtiesDoctorsSchedulesBreaksAndHolidaysEndToEnd() throws Exception {
        // 1. RBAC: unauthenticated schedule read -> 401; patient specialty create -> 403
        mockMvc.perform(post("/api/v1/specialties")
                        .header("Authorization", "Bearer " + patientJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Neurology\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        // 2. Create specialty
        MvcResult specRes = mockMvc.perform(post("/api/v1/specialties")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cardiology\",\"description\":\"Heart clinic\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Cardiology"))
                .andReturn();
        String specialtyId = objectMapper.readTree(specRes.getResponse().getContentAsString()).get("id").asText();

        // 3. Create DOCTOR user & Doctor profile
        MvcResult docUserRes = mockMvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Dr. Ananya Rao",
                                  "email": "ananya.s2w3@carequeue.local",
                                  "password": "DoctorPass@123",
                                  "roles": ["DOCTOR"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String doctorUserId = objectMapper.readTree(docUserRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult docRes = mockMvc.perform(post("/api/v1/doctors")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": "%s",
                                  "specialtyId": "%s",
                                  "qualification": "MD Cardiology",
                                  "consultationDurationMinutes": 20,
                                  "consultationFee": 500.00,
                                  "defaultDailyWalkInLimit": 15
                                }
                                """.formatted(doctorUserId, specialtyId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.specialtyName").value("Cardiology"))
                .andReturn();
        String doctorId = objectMapper.readTree(docRes.getResponse().getContentAsString()).get("id").asText();

        // Public/authenticated doctor read
        mockMvc.perform(get("/api/v1/doctors/" + doctorId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Dr. Ananya Rao"));

        // Referenced specialty cannot be deleted -> 409 CONFLICT
        mockMvc.perform(delete("/api/v1/specialties/" + specialtyId)
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT"));

        // 4. Unauthenticated schedule read -> 401 UNAUTHENTICATED
        mockMvc.perform(get("/api/v1/doctors/" + doctorId + "/schedules"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        // 5. Create weekly schedule
        MvcResult schedRes = mockMvc.perform(post("/api/v1/doctors/" + doctorId + "/schedules")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "dayOfWeek": 1,
                                  "startTime": "09:00:00",
                                  "endTime": "17:00:00",
                                  "effectiveFrom": "2026-01-01",
                                  "active": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String scheduleId = objectMapper.readTree(schedRes.getResponse().getContentAsString()).get("id").asText();

        // Overlapping active schedule -> 409 CONFLICT
        mockMvc.perform(post("/api/v1/doctors/" + doctorId + "/schedules")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "dayOfWeek": 1,
                                  "startTime": "15:00:00",
                                  "endTime": "19:00:00",
                                  "effectiveFrom": "2026-02-01",
                                  "active": true
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT"));

        // 6. Nested breaks: add valid break, reject out-of-window break
        MvcResult brkRes = mockMvc.perform(post("/api/v1/doctors/" + doctorId + "/schedules/" + scheduleId + "/breaks")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "breakStartTime": "13:00:00",
                                  "breakEndTime": "14:00:00",
                                  "label": "Lunch"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.label").value("Lunch"))
                .andReturn();
        String breakId = objectMapper.readTree(brkRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/doctors/" + doctorId + "/schedules/" + scheduleId + "/breaks")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "breakStartTime": "08:00:00",
                                  "breakEndTime": "09:15:00",
                                  "label": "Invalid"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

        // Authenticated patient can read schedules
        mockMvc.perform(get("/api/v1/doctors/" + doctorId + "/schedules")
                        .header("Authorization", "Bearer " + patientJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].breaks[0].id").value(breakId));

        // 7. Doctor status toggle
        mockMvc.perform(patch("/api/v1/doctors/" + doctorId + "/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // 8. Clinic Holidays CRUD
        MvcResult holRes = mockMvc.perform(post("/api/v1/clinic/holidays")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"holidayDate\":\"2026-12-25\",\"description\":\"Christmas\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String holidayId = objectMapper.readTree(holRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/v1/clinic/holidays"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].description").value("Christmas"));

        mockMvc.perform(delete("/api/v1/clinic/holidays/" + holidayId)
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isNoContent());

        // Clean up break & schedule via API
        mockMvc.perform(delete("/api/v1/doctors/" + doctorId + "/schedules/" + scheduleId + "/breaks/" + breakId)
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/api/v1/doctors/" + doctorId + "/schedules/" + scheduleId)
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "dayOfWeek": 1,
                                  "startTime": "10:00:00",
                                  "endTime": "16:00:00",
                                  "effectiveFrom": "2026-01-01",
                                  "active": true
                                }
                                """))
                .andExpect(status().isOk());
    }
}

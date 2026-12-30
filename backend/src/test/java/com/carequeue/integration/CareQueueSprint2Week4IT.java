package com.carequeue.integration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.carequeue.entity.AccountStatus;
import com.carequeue.entity.Role;
import com.carequeue.entity.RoleName;
import com.carequeue.entity.ScheduleExceptionType;
import com.carequeue.entity.User;
import com.carequeue.exception.ScheduleConflictWithBookingsException;
import com.carequeue.repository.RoleRepository;
import com.carequeue.repository.UserRepository;
import com.carequeue.service.DoctorBookingConflictChecker;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class CareQueueSprint2Week4IT {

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
    @MockitoSpyBean private DoctorBookingConflictChecker bookingConflictChecker;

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

        if (!userRepository.existsByEmailIgnoreCase("admin.s2w4@carequeue.local")) {
            Role adminRole = roleRepository.findByName(RoleName.ADMIN).orElseThrow();
            User admin = new User();
            admin.setFullName("S2W4 Admin");
            admin.setEmail("admin.s2w4@carequeue.local");
            admin.setPasswordHash(passwordEncoder.encode("AdminPass@123"));
            admin.setAccountStatus(AccountStatus.ACTIVE);
            admin.setRoles(Set.of(adminRole));
            userRepository.save(admin);
        }

        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "admin.s2w4@carequeue.local",
                                  "password": "AdminPass@123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        adminJwt = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("accessToken").asText();

        if (!userRepository.existsByEmailIgnoreCase("patient.s2w4@carequeue.local")) {
            MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "fullName": "S2W4 Patient",
                                      "email": "patient.s2w4@carequeue.local",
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
                                      "email": "patient.s2w4@carequeue.local",
                                      "password": "Password@123"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andReturn();
            patientJwt = objectMapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();
        }
    }

    @Test
    void scheduleExceptionsSlotsHolidayOverrideAndConflictGuard() throws Exception {
        // Seed specialty, doctor user, doctor profile (30-min slots), and Monday schedule with break
        MvcResult specRes = mockMvc.perform(post("/api/v1/specialties")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Dermatology\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String specialtyId = objectMapper.readTree(specRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult docUserRes = mockMvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Dr. Vikram Joshi",
                                  "email": "vikram.s2w4@carequeue.local",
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
                                  "qualification": "MD Dermatology",
                                  "consultationDurationMinutes": 30,
                                  "consultationFee": 400.00,
                                  "defaultDailyWalkInLimit": 15
                                }
                                """.formatted(doctorUserId, specialtyId)))
                .andExpect(status().isCreated())
                .andReturn();
        String doctorId = objectMapper.readTree(docRes.getResponse().getContentAsString()).get("id").asText();

        // Monday 09:00-11:00 with 10:00-10:30 break => 3 slots (09:00, 09:30, 10:30)
        mockMvc.perform(post("/api/v1/doctors/" + doctorId + "/schedules")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "dayOfWeek": 1,
                                  "startTime": "09:00:00",
                                  "endTime": "11:00:00",
                                  "effectiveFrom": "2027-01-01",
                                  "active": true,
                                  "breaks": [
                                    {"breakStartTime": "10:00:00", "breakEndTime": "10:30:00", "label": "Tea"}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated());

        // RBAC on schedule-exceptions: 401 unauthenticated, 403 patient
        mockMvc.perform(get("/api/v1/doctors/" + doctorId + "/schedule-exceptions"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        mockMvc.perform(post("/api/v1/doctors/" + doctorId + "/schedule-exceptions")
                        .header("Authorization", "Bearer " + patientJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exceptionDate": "2027-01-04",
                                  "exceptionType": "LEAVE",
                                  "reason": "Blocked"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        // Public slots endpoint on normal Monday (2027-01-04) => 3 slots
        mockMvc.perform(get("/api/v1/doctors/" + doctorId + "/slots").param("date", "2027-01-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.slots.length()").value(3));

        // Clinic holiday on Monday 2027-01-11 blocks slots
        mockMvc.perform(post("/api/v1/clinic/holidays")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"holidayDate\":\"2027-01-11\",\"description\":\"Clinic Annual Day\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/doctors/" + doctorId + "/slots").param("date", "2027-01-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holiday").value(true))
                .andExpect(jsonPath("$.slots.length()").value(0));

        // EXTRA_SESSION overrides the holiday => 2 slots (10:00, 10:30)
        MvcResult extraRes = mockMvc.perform(post("/api/v1/doctors/" + doctorId + "/schedule-exceptions")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exceptionDate": "2027-01-11",
                                  "startTime": "10:00:00",
                                  "endTime": "11:00:00",
                                  "exceptionType": "EXTRA_SESSION",
                                  "reason": "Holiday urgent clinic"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String extraId = objectMapper.readTree(extraRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/v1/doctors/" + doctorId + "/slots").param("date", "2027-01-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holiday").value(true))
                .andExpect(jsonPath("$.slots.length()").value(2));

        // Update & delete exception
        mockMvc.perform(put("/api/v1/doctors/" + doctorId + "/schedule-exceptions/" + extraId)
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exceptionDate": "2027-01-11",
                                  "startTime": "10:00:00",
                                  "endTime": "11:30:00",
                                  "exceptionType": "EXTRA_SESSION",
                                  "reason": "Extended holiday clinic"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/doctors/" + doctorId + "/schedule-exceptions/" + extraId)
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isNoContent());

        // 409 SCHEDULE_CONFLICT_WITH_BOOKINGS envelope check
        UUID conflictAppointmentId = UUID.randomUUID();
        doThrow(new ScheduleConflictWithBookingsException(
                "Cannot save leave because active appointments exist",
                List.of(new ScheduleConflictWithBookingsException.AffectedBooking(
                        conflictAppointmentId,
                        LocalDate.of(2027, 1, 18),
                        LocalTime.of(9, 0),
                        LocalTime.of(9, 30),
                        "CONFIRMED"
                ))
        )).when(bookingConflictChecker).ensureNoActiveBookingsForScheduleException(
                eq(UUID.fromString(doctorId)),
                eq(LocalDate.of(2027, 1, 18)),
                any(),
                any(),
                eq(ScheduleExceptionType.LEAVE)
        );

        mockMvc.perform(post("/api/v1/doctors/" + doctorId + "/schedule-exceptions")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exceptionDate": "2027-01-18",
                                  "exceptionType": "LEAVE",
                                  "reason": "Conference"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("SCHEDULE_CONFLICT_WITH_BOOKINGS"))
                .andExpect(jsonPath("$.error.details.affectedBookings[0].appointmentId").value(conflictAppointmentId.toString()));
    }
}

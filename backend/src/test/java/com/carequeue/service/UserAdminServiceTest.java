package com.carequeue.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.carequeue.common.ClockProvider;
import com.carequeue.config.ModelMapperConfig;
import com.carequeue.dto.request.AdminCreateUserRequest;
import com.carequeue.dto.request.AdminUpdateRolesRequest;
import com.carequeue.dto.request.AdminUpdateStatusRequest;
import com.carequeue.dto.response.UserResponse;
import com.carequeue.entity.AccountStatus;
import com.carequeue.entity.Role;
import com.carequeue.entity.RoleName;
import com.carequeue.entity.User;
import com.carequeue.exception.BadRequestException;
import com.carequeue.exception.ConflictException;
import com.carequeue.mapper.UserMapper;
import com.carequeue.repository.RefreshTokenRepository;
import com.carequeue.repository.RoleRepository;
import com.carequeue.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;

    private PasswordEncoder passwordEncoder;
    private UserMapper userMapper;
    private ClockProvider clockProvider;
    private UserAdminService userAdminService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(12);
        userMapper = new UserMapper(new ModelMapperConfig().modelMapper());
        clockProvider = new ClockProvider(Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC));
        userAdminService = new UserAdminService(
                userRepository,
                roleRepository,
                refreshTokenRepository,
                passwordEncoder,
                userMapper,
                clockProvider
        );
    }

    @Test
    void createStaffUserMapsFullNameAndStatusViaModelMapper() {
        Role doctorRole = new Role();
        doctorRole.setName(RoleName.DOCTOR);

        when(userRepository.existsByEmailIgnoreCase("dr.asha@carequeue.local")).thenReturn(false);
        when(roleRepository.findByName(RoleName.DOCTOR)).thenReturn(Optional.of(doctorRole));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
            return u;
        });

        UserResponse created = userAdminService.createStaffUser(new AdminCreateUserRequest(
                "Dr. Asha Verma",
                "Dr.Asha@carequeue.local",
                "+91 9876543210",
                "Doctor@123",
                Set.of(RoleName.DOCTOR)
        ));

        assertEquals("Dr. Asha Verma", created.getName());
        assertEquals("dr.asha@carequeue.local", created.getEmail());
        assertEquals("+919876543210", created.getPhone());
        assertEquals(AccountStatus.ACTIVE, created.getStatus());
        assertEquals(List.of("DOCTOR"), created.getRoles());
    }

    @Test
    void createStaffUserRejectsPatientRole() {
        assertThrows(BadRequestException.class, () -> userAdminService.createStaffUser(
                new AdminCreateUserRequest("Pat", "pat@carequeue.local", null, "Secret@123", Set.of(RoleName.PATIENT))
        ));
    }

    @Test
    void updateRolesPreventsSelfLockoutAndLastAdminRemoval() {
        UUID adminId = UUID.randomUUID();
        Role adminRole = new Role();
        adminRole.setName(RoleName.ADMIN);

        User admin = new User();
        ReflectionTestUtils.setField(admin, "id", adminId);
        admin.setFullName("Root Admin");
        admin.setEmail("admin@carequeue.local");
        admin.setAccountStatus(AccountStatus.ACTIVE);
        admin.setRoles(Set.of(adminRole));

        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        assertThrows(BadRequestException.class, () -> userAdminService.updateRoles(
                adminId,
                adminId,
                new AdminUpdateRolesRequest(Set.of(RoleName.RECEPTIONIST))
        ));

        UUID otherActorId = UUID.randomUUID();
        when(userRepository.countByRolesNameAndAccountStatus(RoleName.ADMIN, AccountStatus.ACTIVE)).thenReturn(1L);

        assertThrows(ConflictException.class, () -> userAdminService.updateRoles(
                adminId,
                otherActorId,
                new AdminUpdateRolesRequest(Set.of(RoleName.RECEPTIONIST))
        ));
    }

    @Test
    void suspendingUserRevokesAllActiveRefreshTokens() {
        UUID targetId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        Role receptionistRole = new Role();
        receptionistRole.setName(RoleName.RECEPTIONIST);

        User target = new User();
        ReflectionTestUtils.setField(target, "id", targetId);
        target.setFullName("Desk Staff");
        target.setEmail("desk@carequeue.local");
        target.setAccountStatus(AccountStatus.ACTIVE);
        target.setRoles(Set.of(receptionistRole));

        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse updated = userAdminService.updateStatus(
                targetId,
                actorId,
                new AdminUpdateStatusRequest(AccountStatus.SUSPENDED)
        );

        assertEquals(AccountStatus.SUSPENDED, updated.getStatus());
        verify(refreshTokenRepository).revokeAllForUser(eq(targetId), eq(clockProvider.instant()));
    }
}

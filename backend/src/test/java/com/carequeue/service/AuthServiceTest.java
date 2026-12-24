package com.carequeue.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.carequeue.common.ClockProvider;
import com.carequeue.common.TokenHashService;
import com.carequeue.config.JwtProperties;
import com.carequeue.dto.request.LoginRequest;
import com.carequeue.dto.request.RegisterRequest;
import com.carequeue.dto.response.UserResponse;
import com.carequeue.entity.AccountStatus;
import com.carequeue.entity.RefreshToken;
import com.carequeue.entity.Role;
import com.carequeue.entity.RoleName;
import com.carequeue.entity.User;
import com.carequeue.exception.ConflictException;
import com.carequeue.exception.ForbiddenException;
import com.carequeue.exception.UnauthorizedException;
import com.carequeue.mapper.UserMapper;
import com.carequeue.repository.RefreshTokenRepository;
import com.carequeue.repository.RoleRepository;
import com.carequeue.repository.UserRepository;
import com.carequeue.security.JwtService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private UserMapper userMapper;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private TokenHashService tokenHashService;
    private JwtProperties jwtProperties;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(12);
        jwtProperties = new JwtProperties(
                "unit-test-secret-key-at-least-32-bytes-long",
                15,
                7,
                "cq_refresh_token",
                false,
                "Lax",
                "XSRF-TOKEN"
        );
        ClockProvider clockProvider = new ClockProvider();
        jwtService = new JwtService(jwtProperties, clockProvider);
        tokenHashService = new TokenHashService();
        authService = new AuthService(
                userRepository,
                roleRepository,
                refreshTokenRepository,
                passwordEncoder,
                jwtService,
                tokenHashService,
                jwtProperties,
                userMapper,
                clockProvider
        );
    }

    @Test
    void registerAssignsPatientRoleOnly() {
        Role patientRole = new Role();
        patientRole.setName(RoleName.PATIENT);
        when(userRepository.existsByEmailIgnoreCase("patient@example.com")).thenReturn(false);
        when(roleRepository.findByName(RoleName.PATIENT)).thenReturn(Optional.of(patientRole));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
            return u;
        });
        when(userMapper.toResponse(any(User.class))).thenReturn(
                new UserResponse(UUID.randomUUID(), "Patient One", "patient@example.com", null, AccountStatus.ACTIVE, List.of("PATIENT"))
        );

        AuthService.IssuedAuth result = authService.register(
                new RegisterRequest("Patient One", "patient@example.com", null, "Secret@123"),
                "127.0.0.1",
                "JUnit"
        );

        assertNotNull(result.response().accessToken());
        assertEquals(List.of("PATIENT"), result.response().user().getRoles());
    }

    @Test
    void registerDuplicateEmailThrowsConflict() {
        when(userRepository.existsByEmailIgnoreCase("dup@example.com")).thenReturn(true);
        assertThrows(ConflictException.class, () -> authService.register(
                new RegisterRequest("Dup", "dup@example.com", null, "Secret@123"),
                "127.0.0.1",
                "JUnit"
        ));
    }

    @Test
    void loginDeniesSuspendedUser() {
        User user = new User();
        user.setEmail("susp@example.com");
        user.setPasswordHash(passwordEncoder.encode("Secret@123"));
        user.setAccountStatus(AccountStatus.SUSPENDED);
        when(userRepository.findByEmailIgnoreCase("susp@example.com")).thenReturn(Optional.of(user));

        assertThrows(ForbiddenException.class, () -> authService.login(
                new LoginRequest("susp@example.com", "Secret@123"),
                "127.0.0.1",
                "JUnit"
        ));
    }

    @Test
    void refreshReplayRevokesEntireTokenFamily() {
        User user = new User();
        user.setEmail("active@example.com");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setRoles(Set.of());

        UUID familyId = UUID.randomUUID();
        RefreshToken alreadyRevoked = new RefreshToken();
        alreadyRevoked.setUser(user);
        alreadyRevoked.setTokenFamilyId(familyId);
        alreadyRevoked.setRevokedAt(Instant.now().minus(1, ChronoUnit.HOURS));
        alreadyRevoked.setExpiresAt(Instant.now().plus(6, ChronoUnit.DAYS));

        String rawToken = "replayed-token";
        when(refreshTokenRepository.findByTokenHashForUpdate(tokenHashService.sha256Hex(rawToken)))
                .thenReturn(Optional.of(alreadyRevoked));

        assertThrows(UnauthorizedException.class, () -> authService.refresh(rawToken, "127.0.0.1", "JUnit"));
        verify(refreshTokenRepository).revokeFamily(any(UUID.class), any(Instant.class));
    }
}

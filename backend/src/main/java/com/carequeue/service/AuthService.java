package com.carequeue.service;

import com.carequeue.common.ClockProvider;
import com.carequeue.common.TokenHashService;
import com.carequeue.config.JwtProperties;
import com.carequeue.dto.request.LoginRequest;
import com.carequeue.dto.request.RegisterRequest;
import com.carequeue.dto.response.AuthResponse;
import com.carequeue.dto.response.SessionResponse;
import com.carequeue.dto.response.UserResponse;
import com.carequeue.entity.AccountStatus;
import com.carequeue.entity.RefreshToken;
import com.carequeue.entity.Role;
import com.carequeue.entity.RoleName;
import com.carequeue.entity.User;
import com.carequeue.exception.ConflictException;
import com.carequeue.exception.ForbiddenException;
import com.carequeue.exception.ResourceNotFoundException;
import com.carequeue.exception.UnauthorizedException;
import com.carequeue.mapper.UserMapper;
import com.carequeue.repository.RefreshTokenRepository;
import com.carequeue.repository.RoleRepository;
import com.carequeue.repository.UserRepository;
import com.carequeue.security.JwtService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    public record IssuedAuth(AuthResponse response, String rawRefreshToken) {}

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenHashService tokenHashService;
    private final JwtProperties jwtProperties;
    private final UserMapper userMapper;
    private final ClockProvider clockProvider;

    @Transactional
    public IssuedAuth register(RegisterRequest req, String ip, String userAgent) {
        String normalizedEmail = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Email is already registered", Map.of("email", "Email is already registered"));
        }

        Role patientRole = roleRepository.findByName(RoleName.PATIENT)
                .orElseThrow(() -> new ResourceNotFoundException("PATIENT role not configured"));

        User user = new User();
        user.setFullName(req.fullName().trim());
        user.setEmail(normalizedEmail);
        String normalizedPhone = req.phone() == null ? null : req.phone().replaceAll("[\\s\\-()]", "").trim();
        user.setPhone(normalizedPhone == null || normalizedPhone.isBlank() ? null : normalizedPhone);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setRoles(Set.of(patientRole));

        User saved = userRepository.save(user);
        return issueSession(saved, UUID.randomUUID(), ip, userAgent);
    }

    @Transactional
    public IssuedAuth login(LoginRequest req, String ip, String userAgent) {
        String normalizedEmail = req.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials"));

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid credentials");
        }
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ForbiddenException("Account is suspended or inactive");
        }

        return issueSession(user, UUID.randomUUID(), ip, userAgent);
    }

    @Transactional(noRollbackFor = {UnauthorizedException.class, ForbiddenException.class})
    public IssuedAuth refresh(String rawRefreshToken, String ip, String userAgent) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedException("Missing refresh token");
        }

        String hash = tokenHashService.sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHashForUpdate(hash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        Instant now = clockProvider.instant();
        if (existing.getRevokedAt() != null) {
            refreshTokenRepository.revokeFamily(existing.getTokenFamilyId(), now);
            throw new UnauthorizedException("Refresh token reuse detected; session family revoked");
        }
        if (existing.getExpiresAt().isBefore(now)) {
            throw new UnauthorizedException("Refresh token expired");
        }

        User user = existing.getUser();
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            refreshTokenRepository.revokeAllForUser(user.getId(), now);
            throw new ForbiddenException("Account is suspended or inactive");
        }

        existing.setRevokedAt(now);
        existing.setLastUsedAt(now);

        IssuedAuth next = issueSession(user, existing.getTokenFamilyId(), ip, userAgent);
        RefreshToken replacement = refreshTokenRepository
                .findByTokenHash(tokenHashService.sha256Hex(next.rawRefreshToken()))
                .orElseThrow();
        existing.setReplacedByTokenId(replacement.getId());
        refreshTokenRepository.save(existing);

        return next;
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(tokenHashService.sha256Hex(rawRefreshToken))
                .ifPresent(token -> {
                    if (token.getRevokedAt() == null) {
                        token.setRevokedAt(clockProvider.instant());
                        refreshTokenRepository.save(token);
                    }
                });
    }

    @Transactional
    public void logoutAll(UUID userId) {
        refreshTokenRepository.revokeAllForUser(userId, clockProvider.instant());
    }

    @Transactional(readOnly = true)
    public UserResponse me(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return userMapper.toResponse(user);
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> listSessions(UUID userId, String currentRawRefreshToken) {
        UUID currentId = null;
        if (currentRawRefreshToken != null && !currentRawRefreshToken.isBlank()) {
            currentId = refreshTokenRepository.findByTokenHash(tokenHashService.sha256Hex(currentRawRefreshToken))
                    .map(RefreshToken::getId)
                    .orElse(null);
        }
        final UUID activeId = currentId;

        return refreshTokenRepository
                .findAllByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(userId, clockProvider.instant())
                .stream()
                .map(rt -> new SessionResponse(
                        rt.getId(),
                        rt.getTokenFamilyId(),
                        rt.getCreatedIp(),
                        rt.getUserAgent(),
                        rt.getCreatedAt(),
                        rt.getLastUsedAt(),
                        rt.getExpiresAt(),
                        rt.getId().equals(activeId)
                ))
                .toList();
    }

    @Transactional
    public void revokeSession(UUID userId, UUID sessionId) {
        RefreshToken token = refreshTokenRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
        if (token.getRevokedAt() == null) {
            token.setRevokedAt(clockProvider.instant());
            refreshTokenRepository.save(token);
        }
    }

    @Transactional
    public void revokeOtherSessions(UUID userId, String currentRawRefreshToken) {
        Instant now = clockProvider.instant();
        if (currentRawRefreshToken == null || currentRawRefreshToken.isBlank()) {
            refreshTokenRepository.revokeAllForUser(userId, now);
            return;
        }
        UUID currentFamilyId = refreshTokenRepository
                .findByTokenHash(tokenHashService.sha256Hex(currentRawRefreshToken))
                .filter(rt -> rt.getUser().getId().equals(userId))
                .map(RefreshToken::getTokenFamilyId)
                .orElse(null);

        if (currentFamilyId == null) {
            refreshTokenRepository.revokeAllForUser(userId, now);
        } else {
            refreshTokenRepository.revokeOtherFamiliesForUser(userId, currentFamilyId, now);
        }
    }

    private IssuedAuth issueSession(User user, UUID familyId, String ip, String userAgent) {
        String rawRefresh = tokenHashService.generateOpaqueToken();
        RefreshToken entity = new RefreshToken();
        entity.setUser(user);
        entity.setTokenHash(tokenHashService.sha256Hex(rawRefresh));
        entity.setTokenFamilyId(familyId);
        entity.setExpiresAt(clockProvider.instant().plus(jwtProperties.refreshTokenDays(), ChronoUnit.DAYS));
        entity.setCreatedIp(ip);
        entity.setUserAgent(userAgent);
        refreshTokenRepository.save(entity);

        String accessToken = jwtService.generateAccessToken(user);
        AuthResponse response = new AuthResponse(
                accessToken,
                "Bearer",
                jwtProperties.accessTokenMinutes() * 60L,
                userMapper.toResponse(user)
        );
        return new IssuedAuth(response, rawRefresh);
    }
}

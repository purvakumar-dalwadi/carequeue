package com.carequeue.service;

import com.carequeue.common.ClockProvider;
import com.carequeue.dto.request.AdminCreateUserRequest;
import com.carequeue.dto.request.AdminUpdateRolesRequest;
import com.carequeue.dto.request.AdminUpdateStatusRequest;
import com.carequeue.dto.request.AdminUpdateUserRequest;
import com.carequeue.dto.response.UserResponse;
import com.carequeue.entity.AccountStatus;
import com.carequeue.entity.Role;
import com.carequeue.entity.RoleName;
import com.carequeue.entity.User;
import com.carequeue.exception.BadRequestException;
import com.carequeue.exception.ConflictException;
import com.carequeue.exception.ResourceNotFoundException;
import com.carequeue.mapper.UserMapper;
import com.carequeue.repository.RefreshTokenRepository;
import com.carequeue.repository.RoleRepository;
import com.carequeue.repository.UserRepository;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin staff and user administration service (Gap G1).
 */
@Service
@RequiredArgsConstructor
public class UserAdminService {

    private static final Set<RoleName> STAFF_ROLES = Set.of(
            RoleName.ADMIN,
            RoleName.DOCTOR,
            RoleName.RECEPTIONIST
    );

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final ClockProvider clockProvider;

    @Transactional(readOnly = true)
    public Page<UserResponse> listUsers(
            RoleName role,
            AccountStatus status,
            String search,
            Pageable pageable
    ) {
        String normalizedSearch = (search == null || search.isBlank())
                ? null
                : "%" + search.trim().toLowerCase() + "%";
        return userRepository.findByFilters(role, status, normalizedSearch, pageable)
                .map(userMapper::toResponse);
    }

    @Transactional
    public UserResponse createStaffUser(AdminCreateUserRequest req) {
        if (req.roles().stream().anyMatch(r -> !STAFF_ROLES.contains(r))) {
            throw new BadRequestException(
                    "Invalid staff role",
                    Map.of("roles", "Staff accounts may only be assigned ADMIN, DOCTOR, or RECEPTIONIST roles")
            );
        }

        String normalizedEmail = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Email is already registered", Map.of("email", "Email is already registered"));
        }

        Set<Role> resolvedRoles = resolveRoles(req.roles());

        User user = new User();
        user.setFullName(req.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPhone(normalizePhone(req.phone()));
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setRoles(resolvedRoles);

        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUser(UUID targetUserId, AdminUpdateUserRequest req) {
        User user = findUserOrThrow(targetUserId);
        user.setFullName(req.fullName().trim());
        user.setPhone(normalizePhone(req.phone()));
        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateRoles(UUID targetUserId, UUID actorUserId, AdminUpdateRolesRequest req) {
        User user = findUserOrThrow(targetUserId);
        boolean removingAdmin = hasRole(user, RoleName.ADMIN) && !req.roles().contains(RoleName.ADMIN);

        if (targetUserId.equals(actorUserId) && removingAdmin) {
            throw new BadRequestException(
                    "Cannot remove your own ADMIN role",
                    Map.of("roles", "Self-lockout is not permitted")
            );
        }
        if (removingAdmin && user.getAccountStatus() == AccountStatus.ACTIVE && isLastActiveAdmin()) {
            throw new ConflictException(
                    "Cannot remove ADMIN role from the last active administrator",
                    Map.of("roles", "At least one active ADMIN must remain")
            );
        }

        user.setRoles(resolveRoles(req.roles()));
        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateStatus(UUID targetUserId, UUID actorUserId, AdminUpdateStatusRequest req) {
        User user = findUserOrThrow(targetUserId);
        AccountStatus targetStatus = req.status();

        if (targetUserId.equals(actorUserId) && targetStatus != AccountStatus.ACTIVE) {
            throw new BadRequestException(
                    "Cannot suspend or deactivate your own account",
                    Map.of("status", "Self-lockout is not permitted")
            );
        }
        if (user.getAccountStatus() == AccountStatus.ACTIVE
                && targetStatus != AccountStatus.ACTIVE
                && hasRole(user, RoleName.ADMIN)
                && isLastActiveAdmin()) {
            throw new ConflictException(
                    "Cannot suspend or deactivate the last active administrator",
                    Map.of("status", "At least one active ADMIN must remain")
            );
        }

        user.setAccountStatus(targetStatus);
        User saved = userRepository.save(user);
        if (targetStatus != AccountStatus.ACTIVE) {
            refreshTokenRepository.revokeAllForUser(targetUserId, clockProvider.instant());
        }
        return userMapper.toResponse(saved);
    }

    private User findUserOrThrow(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Set<Role> resolveRoles(Set<RoleName> roleNames) {
        Set<Role> resolved = new HashSet<>();
        for (RoleName roleName : roleNames) {
            Role role = roleRepository.findByName(roleName)
                    .orElseThrow(() -> new ResourceNotFoundException("Role not configured: " + roleName));
            resolved.add(role);
        }
        return resolved;
    }

    private boolean hasRole(User user, RoleName roleName) {
        return user.getRoles().stream().anyMatch(r -> r.getName() == roleName);
    }

    private boolean isLastActiveAdmin() {
        return userRepository.countByRolesNameAndAccountStatus(RoleName.ADMIN, AccountStatus.ACTIVE) <= 1;
    }

    private String normalizePhone(String phone) {
        if (phone == null) {
            return null;
        }
        String normalized = phone.replaceAll("[\\s\\-()]", "").trim();
        return normalized.isBlank() ? null : normalized;
    }
}

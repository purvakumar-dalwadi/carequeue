package com.carequeue.controller;

import com.carequeue.dto.request.AdminCreateUserRequest;
import com.carequeue.dto.request.AdminUpdateRolesRequest;
import com.carequeue.dto.request.AdminUpdateStatusRequest;
import com.carequeue.dto.request.AdminUpdateUserRequest;
import com.carequeue.dto.response.UserResponse;
import com.carequeue.entity.AccountStatus;
import com.carequeue.entity.RoleName;
import com.carequeue.security.UserPrincipal;
import com.carequeue.service.UserAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin Staff & Users", description = "Admin-only staff provisioning, role assignment, and status management")
@SecurityRequirement(name = "bearerAuth")
public class AdminUserController {

    private final UserAdminService userAdminService;

    @GetMapping
    @Operation(summary = "List users with optional role, accountStatus, and name/email search filters")
    public ResponseEntity<Page<UserResponse>> listUsers(
            @RequestParam(required = false) RoleName role,
            @RequestParam(required = false) AccountStatus accountStatus,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(userAdminService.listUsers(role, accountStatus, search, pageable));
    }

    @PostMapping
    @Operation(summary = "Create a new staff account (ADMIN, DOCTOR, or RECEPTIONIST)")
    public ResponseEntity<UserResponse> createStaffUser(@Valid @RequestBody AdminCreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userAdminService.createStaffUser(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update user profile fields (fullName, phone)")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable UUID id,
            @Valid @RequestBody AdminUpdateUserRequest request
    ) {
        return ResponseEntity.ok(userAdminService.updateUser(id, request));
    }

    @PutMapping("/{id}/roles")
    @Operation(summary = "Replace user roles (enforces self-lockout and last-admin guards)")
    public ResponseEntity<UserResponse> updateRoles(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AdminUpdateRolesRequest request
    ) {
        return ResponseEntity.ok(userAdminService.updateRoles(id, principal.userId(), request));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update account status (ACTIVE, SUSPENDED, INACTIVE) and revoke active tokens on suspension/deactivation")
    public ResponseEntity<UserResponse> updateStatus(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AdminUpdateStatusRequest request
    ) {
        return ResponseEntity.ok(userAdminService.updateStatus(id, principal.userId(), request));
    }
}

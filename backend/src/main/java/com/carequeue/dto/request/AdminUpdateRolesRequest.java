package com.carequeue.dto.request;

import com.carequeue.entity.RoleName;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;

public record AdminUpdateRolesRequest(
        @NotEmpty(message = "At least one role is required")
        Set<RoleName> roles
) {}

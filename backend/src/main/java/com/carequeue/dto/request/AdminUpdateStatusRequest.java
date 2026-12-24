package com.carequeue.dto.request;

import com.carequeue.entity.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record AdminUpdateStatusRequest(
        @NotNull(message = "Account status is required")
        AccountStatus status
) {}

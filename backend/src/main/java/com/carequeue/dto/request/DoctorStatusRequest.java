package com.carequeue.dto.request;

import jakarta.validation.constraints.NotNull;

public record DoctorStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {}

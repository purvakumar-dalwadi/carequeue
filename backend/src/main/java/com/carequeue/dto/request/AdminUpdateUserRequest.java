package com.carequeue.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminUpdateUserRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 150, message = "Full name must be at most 150 characters")
        String fullName,

        @Pattern(
                regexp = "^\\+?[1-9][0-9]{6,14}$",
                message = "Phone must be a valid international or local number (7-15 digits)"
        )
        @Size(max = 25, message = "Phone must be at most 25 characters")
        String phone
) {}

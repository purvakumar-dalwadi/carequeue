package com.carequeue.dto.request;

import com.carequeue.entity.RoleName;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record AdminCreateUserRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 150, message = "Full name must be at most 150 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 255, message = "Email must be at most 255 characters")
        String email,

        @Pattern(
                regexp = "^\\+?[1-9][0-9]{6,14}$",
                message = "Phone must be a valid international or local number (7-15 digits)"
        )
        @Size(max = 25, message = "Phone must be at most 25 characters")
        String phone,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters")
        String password,

        @NotEmpty(message = "At least one staff role is required")
        Set<RoleName> roles
) {}

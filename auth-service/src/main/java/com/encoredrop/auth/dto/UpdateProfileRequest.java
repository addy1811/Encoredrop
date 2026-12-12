package com.encoredrop.auth.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of PATCH /api/auth/me. Every field is optional and only the ones sent are changed.
 * A new password also needs the current one.
 */
public record UpdateProfileRequest(
        @Pattern(regexp = ".*\\S.*", message = "Name must not be blank") @Size(max = 255) String fullName,
        String currentPassword,
        @Size(min = 8, max = 72) String newPassword
) {
}
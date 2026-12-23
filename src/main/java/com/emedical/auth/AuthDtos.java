package com.emedical.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 160) String fullName,
            @NotBlank @Email @Size(max = 254) String email,
            @Size(max = 32) String phone,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotNull Role role,
            @PastOrPresent LocalDate dateOfBirth,
            @Size(max = 24) String gender,
            @Size(max = 3) String bloodGroup,
            Long departmentId,
            @Size(max = 120) String qualification,
            @PositiveOrZero BigDecimal fee) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {
    }

    public record UserSummary(Long id, String fullName, Role role) {
        public static UserSummary from(UserEntity user) {
            return new UserSummary(user.getId(), user.getFullName(), user.getRole());
        }
    }

    public record SessionResponse(String token, UserSummary user) {
    }
}

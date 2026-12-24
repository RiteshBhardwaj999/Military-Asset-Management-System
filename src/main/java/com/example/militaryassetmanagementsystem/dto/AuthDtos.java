package com.example.militaryassetmanagementsystem.dto;

import com.example.militaryassetmanagementsystem.domain.AppUser;
import com.example.militaryassetmanagementsystem.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Authentication and user-management payloads. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record LoginResponse(String token, Instant expiresAt, UserDto user) {
    }

    public record UserDto(Long id, String username, String fullName, Role role, Long baseId, String baseName,
                          boolean active, Instant createdAt) {
        public static UserDto from(AppUser u) {
            return new UserDto(u.getId(), u.getUsername(), u.getFullName(), u.getRole(),
                    u.getBase() == null ? null : u.getBase().getId(),
                    u.getBase() == null ? null : u.getBase().getName(),
                    u.isActive(), u.getCreatedAt());
        }
    }

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 60) @Pattern(regexp = "^[a-zA-Z0-9._-]+$",
                    message = "may contain letters, digits, dot, underscore and dash only") String username,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank @Size(max = 120) String fullName,
            @NotNull Role role,
            Long baseId) {
    }

    public record UpdateUserStatusRequest(@NotNull Boolean active) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100) String newPassword) {
    }
}

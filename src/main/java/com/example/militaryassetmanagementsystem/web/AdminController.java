package com.example.militaryassetmanagementsystem.web;

import com.example.militaryassetmanagementsystem.audit.AuditService;
import com.example.militaryassetmanagementsystem.dto.AuditLogDto;
import com.example.militaryassetmanagementsystem.dto.AuthDtos.CreateUserRequest;
import com.example.militaryassetmanagementsystem.dto.AuthDtos.UpdateUserStatusRequest;
import com.example.militaryassetmanagementsystem.dto.AuthDtos.UserDto;
import com.example.militaryassetmanagementsystem.service.UserService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** User management and audit-trail access. Admin only. */
@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final UserService users;
    private final AuditService audit;

    public AdminController(UserService users, AuditService audit) {
        this.users = users;
        this.audit = audit;
    }

    @GetMapping("/users")
    public List<UserDto> users() {
        return users.list();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto createUser(@Valid @RequestBody CreateUserRequest request) {
        return users.create(request);
    }

    @PatchMapping("/users/{id}/status")
    public UserDto setStatus(@PathVariable Long id, @Valid @RequestBody UpdateUserStatusRequest request) {
        return users.setActive(id, request.active());
    }

    @GetMapping("/audit-logs")
    public List<AuditLogDto> auditLogs(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "500") int limit) {
        return audit.search(startDate, endDate, username, action, Math.clamp(limit, 1, 2000));
    }
}

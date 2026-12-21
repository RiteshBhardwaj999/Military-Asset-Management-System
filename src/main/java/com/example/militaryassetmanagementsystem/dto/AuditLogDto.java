package com.example.militaryassetmanagementsystem.dto;

import com.example.militaryassetmanagementsystem.domain.AuditLog;

import java.time.Instant;

public record AuditLogDto(Long id, Instant occurredAt, String username, String role, String action, String entityType,
                          Long entityId, String httpMethod, String path, Integer statusCode, Long durationMs,
                          String ipAddress, String details) {

    public static AuditLogDto from(AuditLog a) {
        return new AuditLogDto(a.getId(), a.getOccurredAt(), a.getUsername(), a.getRole(), a.getAction(),
                a.getEntityType(), a.getEntityId(), a.getHttpMethod(), a.getPath(), a.getStatusCode(),
                a.getDurationMs(), a.getIpAddress(), a.getDetails());
    }
}

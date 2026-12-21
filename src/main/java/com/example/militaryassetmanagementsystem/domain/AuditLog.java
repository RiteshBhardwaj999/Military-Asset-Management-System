package com.example.militaryassetmanagementsystem.domain;

import jakarta.persistence.*;

import java.time.Instant;

/** Append-only audit record. Never updated or deleted by the application. */
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt = Instant.now();

    @Column(length = 60)
    private String username;

    @Column(length = 30)
    private String role;

    @Column(nullable = false, length = 60)
    private String action;

    @Column(name = "entity_type", length = 60)
    private String entityType;

    @Column(name = "entity_id")
    private Long entityId;

    @Column(name = "http_method", length = 10)
    private String httpMethod;

    @Column(length = 300)
    private String path;

    @Column(name = "status_code")
    private Integer statusCode;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(columnDefinition = "TEXT")
    private String details;

    protected AuditLog() {
    }

    public static AuditLog business(String username, String role, String action, String entityType, Long entityId,
                                    String details) {
        AuditLog log = new AuditLog();
        log.username = username;
        log.role = role;
        log.action = action;
        log.entityType = entityType;
        log.entityId = entityId;
        log.details = details;
        return log;
    }

    public static AuditLog request(String username, String role, String action, String httpMethod, String path,
                                   int statusCode, long durationMs, String ipAddress) {
        AuditLog log = new AuditLog();
        log.username = username;
        log.role = role;
        log.action = action;
        log.httpMethod = httpMethod;
        log.path = truncate(path, 300);
        log.statusCode = statusCode;
        log.durationMs = durationMs;
        log.ipAddress = truncate(ipAddress, 64);
        return log;
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    public Long getId() { return id; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getUsername() { return username; }
    public String getRole() { return role; }
    public String getAction() { return action; }
    public String getEntityType() { return entityType; }
    public Long getEntityId() { return entityId; }
    public String getHttpMethod() { return httpMethod; }
    public String getPath() { return path; }
    public Integer getStatusCode() { return statusCode; }
    public Long getDurationMs() { return durationMs; }
    public String getIpAddress() { return ipAddress; }
    public String getDetails() { return details; }
}

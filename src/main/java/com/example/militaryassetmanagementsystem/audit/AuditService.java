package com.example.militaryassetmanagementsystem.audit;

import com.example.militaryassetmanagementsystem.domain.AuditLog;
import com.example.militaryassetmanagementsystem.dto.AuditLogDto;
import com.example.militaryassetmanagementsystem.repository.AuditLogRepository;
import com.example.militaryassetmanagementsystem.security.CurrentUser;
import com.example.militaryassetmanagementsystem.service.JpqlFilter;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the audit trail. Two kinds of entries are recorded:
 * <ul>
 *   <li><b>Business events</b> (PURCHASE_CREATED, TRANSFER_CREATED, ...) written in the same transaction as the
 *       change itself, so an event is logged if and only if the change was committed.</li>
 *   <li><b>API requests</b> (every mutating call, every 401/403) written by {@link AuditRequestFilter} in their own
 *       transaction, so failed and denied attempts are also kept.</li>
 * </ul>
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger("AUDIT");

    private final AuditLogRepository repository;
    private final ObjectMapper objectMapper;
    private final EntityManager em;

    public AuditService(AuditLogRepository repository, ObjectMapper objectMapper, EntityManager em) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.em = em;
    }

    /** Business event performed by the current user; joins the caller's transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, String entityType, Long entityId, Map<String, ?> details) {
        CurrentUser user = CurrentUser.find().orElse(null);
        recordAs(user == null ? null : user.username(), user == null ? null : user.role().name(),
                action, entityType, entityId, details);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void recordAs(String username, String role, String action, String entityType, Long entityId,
                         Map<String, ?> details) {
        String json = toJson(details);
        repository.save(AuditLog.business(username, role, action, entityType, entityId, json));
        log.info("action={} user={} role={} entity={}#{} details={}", action, username, role, entityType, entityId, json);
    }

    /** API request trace; always in its own transaction so it survives a rolled-back business transaction. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordRequest(String username, String role, String method, String path, int status,
                              long durationMs, String ip) {
        String action = status == 401 ? "API_UNAUTHORIZED" : status == 403 ? "API_FORBIDDEN" : "API_REQUEST";
        repository.save(AuditLog.request(username, role, action, method, path, status, durationMs, ip));
    }

    @Transactional(readOnly = true)
    public List<AuditLogDto> search(LocalDate startDate, LocalDate endDate, String username, String action, int limit) {
        JpqlFilter f = new JpqlFilter("select a from AuditLog a");
        if (startDate != null) f.and("a.occurredAt >= :from", "from", startDate.atStartOfDay().toInstant(ZoneOffset.UTC));
        if (endDate != null) f.and("a.occurredAt < :to", "to", endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC));
        if (username != null && !username.isBlank()) f.and("lower(a.username) = :username", "username", username.toLowerCase());
        if (action != null && !action.isBlank()) f.and("a.action = :action", "action", action);
        return f.orderBy("a.occurredAt desc, a.id desc")
                .list(em, AuditLog.class, limit).stream()
                .map(AuditLogDto::from)
                .toList();
    }

    /** Builds an ordered details map from key/value pairs, skipping null values. */
    public static Map<String, Object> details(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }

    private String toJson(Map<String, ?> details) {
        if (details == null || details.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(details);
        } catch (RuntimeException e) {
            return details.toString();
        }
    }
}

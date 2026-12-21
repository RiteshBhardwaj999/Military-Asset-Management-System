package com.example.militaryassetmanagementsystem.audit;

import com.example.militaryassetmanagementsystem.security.CurrentUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * API logging middleware, registered inside the Spring Security chain (after bearer-token authentication).
 * Every API call is written to the application log; mutating calls (POST/PUT/PATCH/DELETE) and every
 * 401/403 outcome are also persisted to the {@code audit_logs} table.
 */
public class AuditRequestFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger("API");
    private static final Set<String> MUTATING = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final AuditService auditService;

    public AuditRequestFilter(AuditService auditService) {
        this.auditService = auditService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/") || "OPTIONS".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            int status = response.getStatus();
            CurrentUser user = CurrentUser.find().orElse(null);
            String username = user == null ? null : user.username();
            String role = user == null ? null : user.role().name();
            String path = request.getRequestURI() + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
            log.info("{} {} -> {} ({} ms) user={} role={}", request.getMethod(), path, status, ms, username, role);
            if (MUTATING.contains(request.getMethod()) || status == 401 || status == 403) {
                try {
                    auditService.recordRequest(username, role, request.getMethod(), path, status, ms,
                            request.getRemoteAddr());
                } catch (RuntimeException e) {
                    log.error("Failed to persist audit entry for {} {}", request.getMethod(), path, e);
                }
            }
        }
    }
}

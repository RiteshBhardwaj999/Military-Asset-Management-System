package com.example.militaryassetmanagementsystem.security;

import com.example.militaryassetmanagementsystem.domain.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;

/** The authenticated caller, reconstructed from the JWT claims of the current request. */
public record CurrentUser(Long id, String username, String fullName, Role role, Long baseId) {

    public static final String CLAIM_UID = "uid";
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_BASE = "baseId";
    public static final String CLAIM_NAME = "name";
    public static final String CLAIM_TV = "tv";

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public static Optional<CurrentUser> find() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) {
            return Optional.of(fromJwt(token.getToken()));
        }
        return Optional.empty();
    }

    public static CurrentUser require() {
        return find().orElseThrow(() -> new IllegalStateException("No authenticated user in context"));
    }

    static CurrentUser fromJwt(Jwt jwt) {
        return new CurrentUser(
                toLong(jwt.getClaim(CLAIM_UID)),
                jwt.getSubject(),
                jwt.getClaimAsString(CLAIM_NAME),
                Role.valueOf(jwt.getClaimAsString(CLAIM_ROLE)),
                toLong(jwt.getClaim(CLAIM_BASE)));
    }

    private static Long toLong(Object value) {
        if (value instanceof Number n) return n.longValue();
        if (value instanceof String s && !s.isBlank()) return Long.parseLong(s);
        return null;
    }
}

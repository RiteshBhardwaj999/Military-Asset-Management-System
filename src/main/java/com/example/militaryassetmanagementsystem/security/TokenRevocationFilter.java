package com.example.militaryassetmanagementsystem.security;

import com.example.militaryassetmanagementsystem.domain.AppUser;
import com.example.militaryassetmanagementsystem.repository.AppUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Rejects otherwise-valid JWTs whose user has been deactivated or whose {@code token_version}
 * was bumped (e.g. after a password change).
 */
public class TokenRevocationFilter extends OncePerRequestFilter {

    private final AppUserRepository users;

    public TokenRevocationFilter(AppUserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            Jwt jwt = jwtAuth.getToken();
            Object uidClaim = jwt.getClaim(CurrentUser.CLAIM_UID);
            Object tvClaim = jwt.getClaim(CurrentUser.CLAIM_TV);
            Long uid = uidClaim instanceof Number n ? n.longValue() : null;
            Integer tv = tvClaim instanceof Number n ? n.intValue() : null;

            AppUser user = uid == null ? null : users.findById(uid).orElse(null);
            if (user == null || !user.isActive() || tv == null || user.getTokenVersion() != tv) {
                SecurityContextHolder.clearContext();
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                response.getWriter().write(
                        "{\"title\":\"Unauthorized\",\"status\":401,\"detail\":\"Session is no longer valid. Please sign in again.\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}

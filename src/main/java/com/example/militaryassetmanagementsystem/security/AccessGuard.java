package com.example.militaryassetmanagementsystem.security;

import com.example.militaryassetmanagementsystem.exception.ApiException;
import org.springframework.stereotype.Component;

/**
 * Base-scope authorization. URL/role rules live in {@link SecurityConfig}; this class enforces the
 * data-level rule that non-admin users may only see and change records of their own base.
 */
@Component
public class AccessGuard {

    /**
     * Returns the base filter to apply to a read query.
     * Admins get whatever they asked for (null = all bases); everyone else is pinned to their own base.
     */
    public Long scopeBase(Long requestedBaseId) {
        CurrentUser user = CurrentUser.require();
        if (user.isAdmin()) {
            return requestedBaseId;
        }
        if (requestedBaseId != null && !requestedBaseId.equals(user.baseId())) {
            throw ApiException.forbidden("You can only access data for your assigned base");
        }
        return user.baseId();
    }

    /** Throws 403 unless the caller may operate on the given base. */
    public void requireBase(Long baseId) {
        CurrentUser user = CurrentUser.require();
        if (!user.isAdmin() && (baseId == null || !baseId.equals(user.baseId()))) {
            throw ApiException.forbidden("You can only perform operations for your assigned base");
        }
    }
}

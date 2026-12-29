package com.acadsight.backend.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Read access to the authenticated principal of the current request. */
public final class CurrentUser {

    private CurrentUser() {
    }

    /** Null outside an authenticated request (command line, tests calling services directly). */
    public static AcadSightPrincipal orNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof AcadSightPrincipal principal
                ? principal : null;
    }

    public static Long idOrNull() {
        AcadSightPrincipal principal = orNull();
        return principal == null ? null : principal.getUserId();
    }

    public static AcadSightPrincipal require() {
        AcadSightPrincipal principal = orNull();
        if (principal == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required");
        }
        return principal;
    }
}

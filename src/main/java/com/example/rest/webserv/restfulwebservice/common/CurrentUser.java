package com.example.rest.webserv.restfulwebservice.common;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the signed-in user's id and role from the JWT. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "Sign in first");
        }
        return Long.valueOf(jwt.getClaimAsString("uid"));
    }

    /** The JWT of the caller, or null for an anonymous request. */
    public static Jwt jwtOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof Jwt jwt ? jwt : null;
    }

    public static boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    /** Owner or admin may change a resource. */
    public static void requireOwnerOrAdmin(Long ownerId) {
        if (!isAdmin() && !ownerId.equals(id())) {
            throw ApiException.forbidden("Only the owner or an admin can do this");
        }
    }
}

package ba.etf.nwt.communicationservice.security;

import ba.etf.nwt.communicationservice.entity.GatewayUserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Convenience helpers for the current authenticated user.
 * Roles: ADMIN | LEAD | DEVELOPER | CLIENT
 */
public final class SecurityUtils {

    private SecurityUtils() {}

    public static GatewayUserPrincipal currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof GatewayUserPrincipal)) {
            throw new IllegalStateException("No authenticated user in security context");
        }
        return (GatewayUserPrincipal) auth.getPrincipal();
    }

    public static Long currentUserId() {
        return currentUser().getUserId();
    }

    public static String currentRole() {
        return currentUser().getRole();
    }

    public static boolean isAdmin() {
        return "ADMIN".equals(currentRole());
    }

    public static boolean isLead() {
        return "LEAD".equals(currentRole());
    }

    public static boolean isDeveloper() {
        return "DEVELOPER".equals(currentRole());
    }

    public static boolean isClient() {
        return "CLIENT".equals(currentRole());
    }

    /**
     * True if the current user is the given userId — used for ownership checks.
     */
    public static boolean isCurrentUser(Long userId) {
        return currentUserId().equals(userId);
    }
}
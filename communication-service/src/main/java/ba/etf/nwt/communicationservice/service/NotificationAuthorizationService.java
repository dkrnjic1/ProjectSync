package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Centralises all security decisions for the communication service.
 *
 * Core rule: users can only read/manage their own notifications.
 *
 * Notification creation (POST / and POST /batch) is system-internal —
 * the security config will restrict those paths to requests that carry
 * no role header (internal service calls) or ADMIN only.
 *
 * All role constants match the gateway-forwarded X-User-Role values:
 *   ADMIN | LEAD | DEVELOPER | CLIENT
 */
@Service
@RequiredArgsConstructor
public class NotificationAuthorizationService {

    /**
     * Any role can access notifications — but only their own.
     * ADMIN may access any userId.
     */
    public void assertCanAccessUserNotifications(Long userId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isCurrentUser(userId)) return;
        throw forbidden();
    }

    /**
     * Deleting another user's notifications and their cache — ADMIN only.
     * (DELETE /user/{userId}/all performs a transactional cross-repo remove)
     */
    public void assertCanDeleteAllForUser(Long userId) {
        if (SecurityUtils.isAdmin()) return;
        // Non-admin users may only delete their own notifications
        if (SecurityUtils.isCurrentUser(userId)) return;
        throw forbidden();
    }

    /**
     * GET /admin/unread-counts — ADMIN only.
     */
    public void assertIsAdmin() {
        if (SecurityUtils.isAdmin()) return;
        throw forbidden();
    }

    private ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN,
                "You do not have permission to perform this action");
    }
}
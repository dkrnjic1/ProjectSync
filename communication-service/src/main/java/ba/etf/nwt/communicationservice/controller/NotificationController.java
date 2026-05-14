package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.dto.NotificationResponseDto;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.service.NotificationAuthorizationService;
import ba.etf.nwt.communicationservice.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService             service;
    private final NotificationAuthorizationService authz;

    // ─── System-internal creation (no role required — see security config) ────

    /**
     * POST /api/notifications
     * Called by other microservices via Eureka. Not accessible to end users.
     * No authorization check here — the security config permits this path
     * for unauthenticated (system) calls only.
     */
    @PostMapping
    public ResponseEntity<NotificationResponseDto> create(
            @Valid @RequestBody Notification notification) {
        NotificationResponseDto created = service.addNotification(notification);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    /**
     * POST /api/notifications/batch
     * Same system-internal rule as POST /.
     */
    @PostMapping("/batch")
    public ResponseEntity<List<NotificationResponseDto>> sendBatch(
            @RequestBody Map<String, Object> body) {
        String           message   = (String) body.get("message");
        NotificationType type      = NotificationType.valueOf((String) body.get("type"));
        Long             projectId = Long.valueOf(body.get("projectId").toString());
        @SuppressWarnings("unchecked")
        List<Integer> rawIds  = (List<Integer>) body.get("userIds");
        List<Long>    userIds = rawIds.stream().map(Integer::longValue).toList();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.sendBatchNotifications(message, userIds, type, projectId));
    }

    // ─── User-scoped read endpoints ───────────────────────────────────────────

    /**
     * GET /api/notifications/{id}
     * The service resolves which userId owns this notification; we check ownership there.
     * For simplicity the check is done at service level using the notif's userId field.
     */
    @GetMapping("/{id}")
    public ResponseEntity<NotificationResponseDto> getById(@PathVariable Long id) {
        try {
            NotificationResponseDto dto = service.getNotificationById(id);
            // Ownership: only the recipient or ADMIN may read it
            authz.assertCanAccessUserNotifications(dto.getUserId());
            return ResponseEntity.ok(dto);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * GET /api/notifications/user/{userId}
     * ADMIN or the user themselves.
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<NotificationResponseDto>> getAllForUser(
            @PathVariable Long userId) {
        authz.assertCanAccessUserNotifications(userId);
        return ResponseEntity.ok(service.getAllForUser(userId));
    }

    /**
     * GET /api/notifications/user/{userId}/unread
     */
    @GetMapping("/user/{userId}/unread")
    public ResponseEntity<List<NotificationResponseDto>> getUnreadForUser(
            @PathVariable Long userId) {
        authz.assertCanAccessUserNotifications(userId);
        return ResponseEntity.ok(service.getUnreadForUser(userId));
    }

    /**
     * GET /api/notifications/user/{userId}/unread/count
     */
    @GetMapping("/user/{userId}/unread/count")
    public ResponseEntity<Long> countUnreadForUser(@PathVariable Long userId) {
        authz.assertCanAccessUserNotifications(userId);
        return ResponseEntity.ok(service.countUnreadForUser(userId));
    }

    /**
     * GET /api/notifications/user/{userId}/filter?isRead=false
     */
    @GetMapping("/user/{userId}/filter")
    public ResponseEntity<List<NotificationResponseDto>> getByReadStatus(
            @PathVariable Long userId,
            @RequestParam Boolean isRead) {
        authz.assertCanAccessUserNotifications(userId);
        return ResponseEntity.ok(service.getByReadStatus(userId, isRead));
    }

    /**
     * GET /api/notifications/user/{userId}/type/{type}
     */
    @GetMapping("/user/{userId}/type/{type}")
    public ResponseEntity<List<NotificationResponseDto>> getByType(
            @PathVariable Long userId,
            @PathVariable NotificationType type) {
        authz.assertCanAccessUserNotifications(userId);
        return ResponseEntity.ok(service.getByType(userId, type));
    }

    /**
     * GET /api/notifications/user/{userId}/project/{projectId}
     */
    @GetMapping("/user/{userId}/project/{projectId}")
    public ResponseEntity<List<NotificationResponseDto>> getByProject(
            @PathVariable Long userId,
            @PathVariable Long projectId) {
        authz.assertCanAccessUserNotifications(userId);
        return ResponseEntity.ok(service.getByProject(userId, projectId));
    }

    /**
     * GET /api/notifications/user/{userId}/search
     */
    @GetMapping("/user/{userId}/search")
    public ResponseEntity<List<NotificationResponseDto>> getFiltered(
            @PathVariable  Long userId,
            @RequestParam(required = false) NotificationType type,
            @RequestParam(required = false) Boolean isRead,
            @RequestParam(required = false) Long projectId) {
        authz.assertCanAccessUserNotifications(userId);
        return ResponseEntity.ok(service.getFiltered(userId, type, isRead, projectId));
    }

    // ─── Mutation endpoints ───────────────────────────────────────────────────

    /**
     * POST /api/notifications/mark-read/{id}
     */
    @PostMapping("/mark-read/{id}")
    public ResponseEntity<NotificationResponseDto> markAsRead(@PathVariable Long id) {
        try {
            NotificationResponseDto dto = service.getNotificationById(id);
            authz.assertCanAccessUserNotifications(dto.getUserId());
            return ResponseEntity.ok(service.markAsRead(id));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * POST /api/notifications/user/{userId}/mark-all-read
     */
    @PostMapping("/user/{userId}/mark-all-read")
    public ResponseEntity<Map<String, Integer>> markAllRead(@PathVariable Long userId) {
        authz.assertCanAccessUserNotifications(userId);
        int updated = service.bulkMarkAsReadForUser(userId);
        return ResponseEntity.ok(Map.of("updated", updated));
    }

    /**
     * DELETE /api/notifications/{id}
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        try {
            NotificationResponseDto dto = service.getNotificationById(id);
            authz.assertCanAccessUserNotifications(dto.getUserId());
            service.deleteNotification(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * DELETE /api/notifications/user/{userId}/all
     * Transactional cross-repo remove. ADMIN or the user themselves.
     */
    @DeleteMapping("/user/{userId}/all")
    public ResponseEntity<Void> removeUserAndNotifications(@PathVariable Long userId) {
        authz.assertCanDeleteAllForUser(userId);
        service.removeUserAndNotifications(userId);
        return ResponseEntity.noContent().build();
    }

    // ─── Admin endpoints ──────────────────────────────────────────────────────

    /**
     * GET /api/notifications/admin/unread-counts
     * ADMIN only.
     */
    @GetMapping("/admin/unread-counts")
    public ResponseEntity<Map<Long, Long>> unreadCountsAllUsers() {
        authz.assertIsAdmin();
        return ResponseEntity.ok(service.getUnreadCountsAllUsers());
    }
}
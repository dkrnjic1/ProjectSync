package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.dto.NotificationResponseDto;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    public ResponseEntity<NotificationResponseDto> getById(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(service.getNotificationById(id));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<NotificationResponseDto>> getAllForUser(@PathVariable Long userId) {
        return ResponseEntity.ok(service.getAllForUser(userId));
    }

    @GetMapping("/user/{userId}/unread")
    public ResponseEntity<List<NotificationResponseDto>> getUnreadForUser(@PathVariable Long userId) {
        return ResponseEntity.ok(service.getUnreadForUser(userId));
    }

    @GetMapping("/user/{userId}/unread/count")
    public ResponseEntity<Long> countUnreadForUser(@PathVariable Long userId) {
        return ResponseEntity.ok(service.countUnreadForUser(userId));
    }

    @PostMapping
    public ResponseEntity<NotificationResponseDto> create(@Valid @RequestBody Notification notification) {
        NotificationResponseDto created = service.addNotification(notification);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @PostMapping("/mark-read/{id}")
    public ResponseEntity<NotificationResponseDto> markAsRead(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(service.markAsRead(id));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        try {
            service.deleteNotification(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
    // ── NON-TRIVIAL 1: Batch send — one message to many users ─────────────────
    // POST /api/notifications/batch
    // Body: { "message": "System maintenance tonight", "userIds": [1, 2, 3] }
    @PostMapping("/batch")
    public ResponseEntity<List<NotificationResponseDto>> sendBatch(
            @RequestBody Map<String, Object> body) {
        String message = (String) body.get("message");
        @SuppressWarnings("unchecked")
        List<Integer> rawIds = (List<Integer>) body.get("userIds");
        List<Long> userIds = rawIds.stream().map(Integer::longValue).toList();
        NotificationType type = (NotificationType) body.get("type");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.sendBatchNotifications(message, userIds, type));
    }

    // ── NON-TRIVIAL 2: Bulk mark-as-read via single UPDATE query ──────────────
    // POST /api/notifications/user/{userId}/mark-all-read
    @PostMapping("/user/{userId}/mark-all-read")
    public ResponseEntity<Map<String, Integer>> markAllRead(@PathVariable Long userId) {
        int updated = service.bulkMarkAsReadForUser(userId);
        return ResponseEntity.ok(Map.of("updated", updated));
    }

    // ── NON-TRIVIAL 3: Transactional cross-repo remove ────────────────────────
    // DELETE /api/notifications/user/{userId}/all
    // Deletes all notifications for a user AND evicts them from user cache atomically
    @DeleteMapping("/user/{userId}/all")
    public ResponseEntity<Void> removeUserAndNotifications(@PathVariable Long userId) {
        service.removeUserAndNotifications(userId);
        return ResponseEntity.noContent().build();
    }

    // ── NON-TRIVIAL 4: Custom JPQL inbox search ───────────────────────────────
    // GET /api/notifications/user/{userId}/search?keyword=maintenance
    @GetMapping("/user/{userId}/search")
    public ResponseEntity<List<NotificationResponseDto>> searchInbox(
            @PathVariable Long userId,
            @RequestParam String keyword) {
        return ResponseEntity.ok(service.searchInbox(userId, keyword));
    }

    // ── NON-TRIVIAL 5: Admin — unread counts across all users ────────────────
    // GET /api/notifications/admin/unread-counts
    @GetMapping("/admin/unread-counts")
    public ResponseEntity<Map<Long, Long>> unreadCountsAllUsers() {
        return ResponseEntity.ok(service.getUnreadCountsAllUsers());
    }
}
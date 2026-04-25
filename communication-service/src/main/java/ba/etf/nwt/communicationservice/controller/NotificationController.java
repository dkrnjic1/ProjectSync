package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.exception.NoUnreadNotificationsException;
import ba.etf.nwt.communicationservice.exception.UserNotFoundException;
import ba.etf.nwt.communicationservice.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Notification> getById(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(service.getNotificationById(id));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Notification>> getAllForUser(@PathVariable Long userId) {
        return ResponseEntity.ok(service.getAllForUser(userId));
    }

    @GetMapping("/user/{userId}/unread")
    public ResponseEntity<List<Notification>> getUnreadForUser(@PathVariable Long userId) {
        /*if (!service.userExists(userId)) {
            throw new UserNotFoundException(userId);
        }

        List<Notification> unread = service.getUnreadForUser(userId);

        if (unread.isEmpty()) {
            throw new NoUnreadNotificationsException(userId);
        }

        return ResponseEntity.ok(unread);*/
        return ResponseEntity.ok(service.getUnreadForUser(userId));
    }

    @GetMapping("/user/{userId}/unread/count")
    public ResponseEntity<Long> countUnreadForUser(@PathVariable Long userId) {
        return ResponseEntity.ok(service.countUnreadForUser(userId));
    }

    @PostMapping
    public ResponseEntity<Notification> create(@Valid @RequestBody Notification notification) {
        Notification created = service.addNotification(notification);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @PostMapping("/mark-read/{id}")
    public ResponseEntity<Notification> markAsRead(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(service.markAsRead(id));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/user/{userId}/mark-all-read")
    public ResponseEntity<List<Notification>> markAllAsRead(@PathVariable Long userId) {
        return ResponseEntity.ok(service.markAllAsReadForUser(userId));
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
}
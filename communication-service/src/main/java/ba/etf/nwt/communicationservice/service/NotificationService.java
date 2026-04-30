package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.dto.NotificationResponseDto;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import ba.etf.nwt.communicationservice.dto.NotificationResponseDto;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.repository.UserCacheRepository;
import ba.etf.nwt.communicationservice.scheduler.UserCacheSyncScheduler;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import java.util.List;

@Transactional
@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final UserCacheService userCacheService;
    private final UserCacheRepository userCacheRepository;
    private final UserCacheSyncScheduler userCacheScheduler;
    private final NotificationRepository notificationRepository;


    public NotificationService(NotificationRepository repository,
                               UserCacheService userCacheService, UserCacheRepository userCacheRepository, UserCacheSyncScheduler userCacheScheduler, NotificationRepository notificationRepository) {
        this.repository = repository;
        this.userCacheService = userCacheService;
        this.userCacheRepository = userCacheRepository;
        this.userCacheScheduler = userCacheScheduler;
        this.notificationRepository = notificationRepository;
    }

    public NotificationResponseDto addNotification(Notification notification) {

        userCacheService.getOrFetchUser(notification.getUserId());

        Notification saved = repository.save(notification);
        return mapToResponse(saved);
    }

    public NotificationResponseDto getNotificationById(Long id) {
        Notification notification = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found with id: " + id));

        return mapToResponse(notification);
    }

    public List<NotificationResponseDto> getAllForUser(Long userId) {
        return repository.findByUserId(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<NotificationResponseDto> getUnreadForUser(Long userId) {
        return repository.findByUserIdAndIsRead(userId, false)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public long countUnreadForUser(Long userId) {
        return repository.countByUserIdAndIsRead(userId, false);
    }

    public NotificationResponseDto markAsRead(Long id) {
        Notification n = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found with id: " + id));

        n.setIsRead(true);
        Notification saved = repository.save(n);

        return mapToResponse(saved);
    }

    public List<NotificationResponseDto> markAllAsReadForUser(Long userId) {
        List<Notification> unread = repository.findByUserIdAndIsRead(userId, false);

        unread.forEach(n -> n.setIsRead(true));

        return repository.saveAll(unread)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public void deleteNotification(Long id) {
        if (!repository.existsById(id)) {
            throw new RuntimeException("Notification not found with id: " + id);
        }
        repository.deleteById(id);
    }

    private NotificationResponseDto mapToResponse(Notification notification) {

        String fullName;

        try {
            fullName = userCacheService.getUserFullName(notification.getUserId());
        } catch (Exception e) {
            fullName = "Unknown User";
        }

        return new NotificationResponseDto(
                notification.getNotificationId(),
                notification.getUserId(),
                fullName,
                notification.getMessage(),
                notification.getType(),
                notification.getIsRead(),
                notification.getCreatedAt()
        );
    }
    // ── NON-TRIVIAL 1: Batch insert — all-or-nothing transaction ─────────────
    // Sends the same message text to multiple userIds in one request.
    // Both the user-cache warm-up calls and the notification saves happen
    // inside a single @Transactional boundary — any failure rolls everything back.

    public List<NotificationResponseDto> sendBatchNotifications(String message, List<Long> userIds,  NotificationType type
    ) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Message must not be blank");
        }
        if (userIds == null || userIds.isEmpty()) {
            throw new IllegalArgumentException("At least one recipient is required");
        }

        if (type == null) {
            throw new IllegalArgumentException("Notification type must not be null");
        }

        List<NotificationResponseDto> results = new ArrayList<>();

        for (Long userId : userIds) {
            // Warm up cache for this user (also transactional — part of same boundary)
            userCacheScheduler.cacheUserIfAbsent(userId);

            Notification n = new Notification();
            n.setUserId(userId);
            n.setMessage(message);
            n.setIsRead(false);
            n.setType(type);

            Notification saved = notificationRepository.save(n);
            results.add(mapToResponse(saved));
        }

        return results;
    }

    // ── NON-TRIVIAL 2: Bulk mark-as-read — single UPDATE via custom JPQL ─────
    // Uses the @Modifying @Query in the repository so that JPA issues a single
    // UPDATE statement instead of fetching every entity and saving them one by one.
    // Returns the number of rows updated for the caller to confirm.

    public int bulkMarkAsReadForUser(Long userId) {
        return notificationRepository.bulkMarkAsReadForUser(userId);
    }

    // ── NON-TRIVIAL 3: Transactional cross-repo operation ────────────────────
    // "Delete all notifications for a user AND remove them from user cache" —
    // two repositories touched in one transaction. If the cache removal fails
    // the notification deletes are rolled back, keeping state consistent.

    public void removeUserAndNotifications(Long userId) {
        List<Notification> notifications = notificationRepository.findByUserId(userId);
        if (!notifications.isEmpty()) {
            notificationRepository.deleteAll(notifications);
        }
        // Also evict the user from the local cache table
        userCacheRepository.findByUserId(userId)
                .ifPresent(userCacheRepository::delete);
    }

    // ── NON-TRIVIAL 4: Custom JPQL search by keyword within a user's inbox ───

    public List<NotificationResponseDto> searchInbox(Long userId, String keyword) {
        return notificationRepository.searchByKeywordForUser(userId, keyword).stream()
                .map(this::mapToResponse)
                .toList();
    }

    // ── NON-TRIVIAL 5: Unread count grouped by user ───────────────────────────
    // Returns a map of userId → unreadCount across all users.
    // The GROUP BY in the custom JPQL cannot be expressed as a derived method name.

    public Map<Long, Long> getUnreadCountsAllUsers() {
        List<Object[]> raw = notificationRepository.countUnreadGroupedByUser();
        Map<Long, Long> result = new LinkedHashMap<>();
        for (Object[] row : raw) {
            result.put((Long) row[0], (Long) row[1]);
        }
        return result;
    }
}
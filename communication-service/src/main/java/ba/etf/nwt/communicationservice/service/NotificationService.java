package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.dto.NotificationResponseDto;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.entity.ProjectCache;
import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.repository.ProjectCacheRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import ba.etf.nwt.communicationservice.repository.UserCacheRepository;
import ba.etf.nwt.communicationservice.scheduler.UserCacheSyncScheduler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Transactional
@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final UserCacheService userCacheService;
    private final UserCacheRepository userCacheRepository;
    private final UserCacheSyncScheduler userCacheScheduler;
    private final NotificationRepository notificationRepository;
    private final ProjectCacheService projectCacheService;
    private final ProjectCacheRepository projectCacheRepository;



    public NotificationService(NotificationRepository repository,
                               UserCacheService userCacheService, UserCacheRepository userCacheRepository, UserCacheSyncScheduler userCacheScheduler, NotificationRepository notificationRepository, ProjectCacheService projectCacheService, ProjectCacheRepository projectCacheRepository) {
        this.repository = repository;
        this.userCacheService = userCacheService;
        this.userCacheRepository = userCacheRepository;
        this.userCacheScheduler = userCacheScheduler;
        this.notificationRepository = notificationRepository;
        this.projectCacheService = projectCacheService;
        this.projectCacheRepository = projectCacheRepository;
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
    // Entity graph — all notifications for user with project + user data ──
    // Uses the "Notification.withCaches" graph declared on the entity so JPA
    // fetches Notification JOIN ProjectCache JOIN UserCache in one SQL query.

    public List<NotificationResponseDto> getAllForUser(Long userId) {
        return notificationRepository.findAllForUserWithCaches(userId)
                .stream().map(this::mapToResponse).toList();
    }
    //-------Filtering--------

    // Filter by read/unread (entity graph) ──────────────────

    public List<NotificationResponseDto> getByReadStatus(Long userId, Boolean isRead) {
        return notificationRepository.findByUserIdAndIsReadWithCaches(userId, isRead)
                .stream().map(this::mapToResponse).toList();
    }
    // Filter by notification type (entity graph) ─────────────

    public List<NotificationResponseDto> getByType(Long userId, NotificationType type) {
        return notificationRepository.findByUserIdAndTypeWithCaches(userId, type)
                .stream().map(this::mapToResponse).toList();
    }

    // Filter by project (entity graph) ───────────────────────

    public List<NotificationResponseDto> getByProject(Long userId, Long projectId) {
        return notificationRepository.findByUserIdAndProjectIdWithCaches(userId, projectId)
                .stream().map(this::mapToResponse).toList();
    }

    // Combined optional filter (type + read + project) ────────
    // Single endpoint lets the client pass any combination of the three filters.
    // Each null parameter means "no filter on this dimension".

    public List<NotificationResponseDto> getFiltered(Long userId,
                                                     NotificationType type,
                                                     Boolean isRead,
                                                     Long projectId) {
        return notificationRepository.findByUserIdFiltered(userId, type, isRead, projectId)
                .stream().map(this::mapToResponse).toList();
    }

    //Batch insert — all-or-nothing transaction ─────────────
    // Sends the same message text to multiple userIds in one request.
    // Both the user-cache warm-up calls and the notification saves happen
    // inside a single @Transactional boundary — any failure rolls everything back.

    public List<NotificationResponseDto> sendBatchNotifications(String message, List<Long> userIds,  NotificationType type, Long projectId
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
        projectCacheService.syncProject(projectId);
        List<NotificationResponseDto> results = new ArrayList<>();

        for (Long userId : userIds) {
            // Warm up cache for this user (also transactional — part of same boundary)
            userCacheScheduler.cacheUserIfAbsent(userId);

            Notification n = new Notification();
            n.setUserId(userId);
            n.setProjectId(projectId);
            n.setMessage(message);
            n.setIsRead(false);
            n.setType(type);

            Notification saved = notificationRepository.save(n);
            results.add(mapToResponse(saved));
        }

        return results;
    }

    // Bulk mark-as-read — single UPDATE via custom JPQL ─────
    // Uses the @Modifying @Query in the repository so that JPA issues a single
    // UPDATE statement instead of fetching every entity and saving them one by one.
    // Returns the number of rows updated for the caller to confirm.

    public int bulkMarkAsReadForUser(Long userId) {
        return notificationRepository.bulkMarkAsReadForUser(userId);
    }

    // Transactional cross-repo operation ────────────────────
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

    // Admin: Unread count grouped by user ───────────────────────────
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
    // ── Title builder ─────────────────────────────────────────────────────────
    // Centralised so the rule is in one place — change the wording here and
    // every code path that calls mapToDto gets the update automatically.

    static String buildTitle(NotificationType type, String projectName) {
        String name = (projectName != null) ? projectName : "Unknown project";
        return switch (type) {
            case COMMENT           -> "New comment on " + name;
            case TASK_ASSIGNMENT   -> "New task for you on " + name;
            case PROJECT_ACTIVITY  -> "New activity on " + name;
        };
    }
    // ── Internal helpers ──────────────────────────────────────────────────────

    private void ensureCachesPopulated(Long userId, Long projectId) {
        userCacheScheduler.cacheUserIfAbsent(userId);
        projectCacheService.syncProject(projectId);
    }
    // ── Mapping  ──────────────────────────────────────────────────────
    private NotificationResponseDto mapToResponse(Notification n) {
        // Use association if already loaded by entity graph, otherwise fall back to repo
        ProjectCache pc = n.getProjectCache() != null
                ? n.getProjectCache()
                : projectCacheRepository.findByProjectId(n.getProjectId()).orElse(null);

        UserCache uc = n.getUserCache() != null
                ? n.getUserCache()
                : userCacheRepository.findByUserId(n.getUserId()).orElse(null);

        String projectName       = pc != null ? pc.getName()      : null;
        String recipientFullName = uc != null ? uc.getFullName()  : null;

        return new NotificationResponseDto(
                n.getNotificationId(),
                n.getUserId(),
                n.getProjectId(),
                n.getType(),
                buildTitle(n.getType(), projectName),
                n.getMessage(),
                n.getIsRead(),
                projectName,
                recipientFullName
        );
    }
}


package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.dto.NotificationResponseDto;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final UserCacheService userCacheService;

    public NotificationService(NotificationRepository repository,
                               UserCacheService userCacheService) {
        this.repository = repository;
        this.userCacheService = userCacheService;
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
}
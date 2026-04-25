package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    public Notification addNotification(Notification notification) {
        return repository.save(notification);
    }

    public Notification getNotificationById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found with id: " + id));
    }

    public List<Notification> getAllForUser(Long userId) {
        return repository.findByUserId(userId);
    }

    public List<Notification> getUnreadForUser(Long userId) {
        return repository.findByUserIdAndIsRead(userId, false);
    }

    public long countUnreadForUser(Long userId) {
        return repository.countByUserIdAndIsRead(userId, false);
    }



    public Notification markAsRead(Long id) {
        Notification n = getNotificationById(id);
        n.setIsRead(true);
        return repository.save(n);
    }

    public List<Notification> markAllAsReadForUser(Long userId) {
        List<Notification> unread = repository.findByUserIdAndIsRead(userId, false);
        unread.forEach(n -> n.setIsRead(true));
        return repository.saveAll(unread);
    }

    public void deleteNotification(Long id) {
        if (!repository.existsById(id)) {
            throw new RuntimeException("Notification not found with id: " + id);
        }
        repository.deleteById(id);
    }
}

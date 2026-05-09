package ba.etf.nwt.communicationservice;

import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.CommentRepository;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.repository.UserCacheRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(
            CommentRepository commentRepository,
            NotificationRepository notificationRepository,
            UserCacheRepository userCacheRepository
    ) {
        return args -> {

            if (commentRepository.count() > 0 || notificationRepository.count() > 0) {
                return;
            }

            // ── SAFE USER CREATION (no external dependency) ─────────────
            UserCache user1 = getOrCreateUser(userCacheRepository, 2L, "User Two", "user2@test.com");
            UserCache user2 = getOrCreateUser(userCacheRepository, 3L, "User Three", "user3@test.com");
            UserCache user3 = getOrCreateUser(userCacheRepository, 4L, "User Four", "user4@test.com");

            // ── COMMENTS ────────────────────────────────────────────────
            Comment comment1 = new Comment();
            comment1.setProjectId(1L);
            comment1.setUserCache(user1);
            comment1.setContent("Postavljen je početni model baze podataka.");
            comment1.setCreatedAt(LocalDateTime.now().minusDays(2));
            commentRepository.save(comment1);

            Comment comment2 = new Comment();
            comment2.setProjectId(1L);
            comment2.setUserCache(user2);
            comment2.setContent("Login modul je u toku, backend dio je završen.");
            comment2.setCreatedAt(LocalDateTime.now().minusDays(1));
            commentRepository.save(comment2);

            Comment comment3 = new Comment();
            comment3.setProjectId(1L);
            comment3.setUserCache(user3);
            comment3.setContent("Dodati progres bar na dashboard.");
            comment3.setCreatedAt(LocalDateTime.now());
            commentRepository.save(comment3);

            // ── NOTIFICATIONS ───────────────────────────────────────────
            createNotification(notificationRepository,
                    3L,
                    "Dodijeljen vam je task: Implementacija login modula",
                    NotificationType.TASK_ASSIGNMENT,
                    false);

            createNotification(notificationRepository,
                    4L,
                    "Novi komentar na projektu MobileShop Platform",
                    NotificationType.COMMENT,
                    false);

            createNotification(notificationRepository,
                    2L,
                    "Klijent je pregledao projekat i ostavio komentar",
                    NotificationType.PROJECT_ACTIVITY,
                    true);

            System.out.println("Communication-service demo data initialized successfully.");
        };
    }

    private UserCache getOrCreateUser(UserCacheRepository repo,
                                      Long id,
                                      String name,
                                      String email) {
        return repo.findByUserId(id)
                .orElseGet(() -> {
                    UserCache u = new UserCache();
                    u.setUserId(id);
                    u.setFullName(name);
                    u.setEmail(email);
                    return repo.save(u);
                });
    }

    private void createNotification(NotificationRepository repo,
                                    Long userId,
                                    String message,
                                    NotificationType type,
                                    boolean isRead) {

        Notification n = new Notification();
        n.setUserId(userId);
        n.setMessage(message);
        n.setType(type);
        n.setIsRead(isRead);
        n.setCreatedAt(LocalDateTime.now());

        repo.save(n);
    }
}
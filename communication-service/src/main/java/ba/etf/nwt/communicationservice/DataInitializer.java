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
    CommandLineRunner initData(CommentRepository commentRepository, NotificationRepository notificationRepository, UserCacheRepository userCacheRepository
    ) {
        return args -> {
            if (commentRepository.count() == 0 && notificationRepository.count() == 0) {

                UserCache user1 = userCacheRepository.findById(2L).orElseThrow();
                UserCache user2 = userCacheRepository.findById(3L).orElseThrow();
                UserCache user3 = userCacheRepository.findById(4L).orElseThrow();
                Comment comment1 = new Comment();
                comment1.setProjectId(1L);
                comment1.setUserCache(user1);
                comment1.setContent("Postavljen je pocetni model baze podataka.");
                comment1.setCreatedAt(LocalDateTime.of(2026, 3, 28, 10, 15));
                commentRepository.save(comment1);

                Comment comment2 = new Comment();
                comment2.setProjectId(1L);
                comment2.setUserCache(user2);
                comment2.setContent("Login modul je u toku, backend dio je zavrsen.");
                comment2.setCreatedAt(LocalDateTime.of(2026, 3, 29, 14, 20));
                commentRepository.save(comment2);

                Comment comment3 = new Comment();
                comment3.setProjectId(1L);
                comment3.setUserCache(user3);
                comment3.setContent("Molim da na dashboardu bude vidljiv procenat napretka projekta.");
                comment3.setCreatedAt(LocalDateTime.of(2026, 3, 29, 16, 5));
                commentRepository.save(comment3);

                Notification notification1 = new Notification();
                notification1.setUserId(3L);
                notification1.setMessage("Dodijeljen vam je task: Implementacija login modula");
                notification1.setType(NotificationType.TASK_ASSIGNMENT);
                notification1.setIsRead(false);
                notification1.setCreatedAt(LocalDateTime.of(2026, 3, 27, 9, 0));
                notificationRepository.save(notification1);

                Notification notification2 = new Notification();
                notification2.setUserId(4L);
                notification2.setMessage("Novi komentar na projektu MobileShop Platform");
                notification2.setType(NotificationType.COMMENT);
                notification2.setIsRead(false);
                notification2.setCreatedAt(LocalDateTime.of(2026, 3, 29, 16, 5));
                notificationRepository.save(notification2);

                Notification notification3 = new Notification();
                notification3.setUserId(2L);
                notification3.setMessage("Klijent je pregledao projekat i ostavio komentar");
                notification3.setType(NotificationType.PROJECT_ACTIVITY);
                notification3.setIsRead(true);
                notification3.setCreatedAt(LocalDateTime.of(2026, 3, 29, 16, 6));
                notificationRepository.save(notification3);
            }
        };
    }
}
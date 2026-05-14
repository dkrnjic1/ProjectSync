package ba.etf.nwt.communicationservice;

import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.entity.ProjectCache;
import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.CommentRepository;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.repository.ProjectCacheRepository;
import ba.etf.nwt.communicationservice.repository.UserCacheRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.util.List;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(CommentRepository commentRepository, NotificationRepository notificationRepository, UserCacheRepository userCacheRepository, ProjectCacheRepository projectCacheRepository
    ) {
        return args -> {
            if (commentRepository.count() == 0 && notificationRepository.count() == 0) {
                UserCache u1 = new UserCache(1L, "Amina Admin", "amina@projectsync.ba");
                UserCache u2 = new UserCache(2L, "Haris Contributor", "haris@projectsync.ba");
                UserCache u3 = new UserCache(3L, "Lejla Contributor", "lejla@projectsync.ba");
                UserCache u4 = new UserCache(4L, "Firma Alfa d.o.o.", "alfa@client.ba");

                userCacheRepository.saveAll(List.of(u1, u2, u3, u4));

                ProjectCache p1 = new ProjectCache(1L, "Demo Project", 3L,4L, LocalDateTime.of(2026, 3, 28, 10, 30));

                projectCacheRepository.save(p1);

                Comment comment1 = new Comment();
                comment1.setProjectId(1L);
                comment1.setUserCache(u1);
                comment1.setContent("Postavljen je pocetni model baze podataka.");
                comment1.setCreatedAt(LocalDateTime.of(2026, 3, 28, 10, 15));
                commentRepository.save(comment1);

                Comment comment2 = new Comment();
                comment2.setProjectId(1L);
                comment2.setUserCache(u2);
                comment2.setContent("Login modul je u toku, backend dio je zavrsen.");
                comment2.setCreatedAt(LocalDateTime.of(2026, 3, 29, 14, 20));
                commentRepository.save(comment2);

                Comment comment3 = new Comment();
                comment3.setProjectId(1L);
                comment3.setUserCache(u3);
                comment3.setContent("Molim da na dashboardu bude vidljiv procenat napretka projekta.");
                comment3.setCreatedAt(LocalDateTime.of(2026, 3, 29, 16, 5));
                commentRepository.save(comment3);

                Notification notification1 = new Notification();
                notification1.setUserId(2L);
                notification1.setProjectId(1L);
                notification1.setMessage("Dodijeljen vam je task: Implementacija login modula");
                notification1.setType(NotificationType.TASK_ASSIGNMENT);
                notification1.setIsRead(false);
                notification1.setCreatedAt(LocalDateTime.of(2026, 3, 27, 9, 0));
                notificationRepository.save(notification1);

                Notification notification2 = new Notification();
                notification2.setUserId(3L);
                notification2.setProjectId(1L);
                notification2.setMessage("Novi komentar na projektu MobileShop Platform");
                notification2.setType(NotificationType.COMMENT);
                notification2.setIsRead(false);
                notification2.setCreatedAt(LocalDateTime.of(2026, 3, 29, 16, 5));
                notificationRepository.save(notification2);

                Notification notification3 = new Notification();
                notification3.setUserId(1L);
                notification2.setProjectId(1L);
                notification3.setMessage("Klijent je pregledao projekat i ostavio komentar");
                notification3.setType(NotificationType.PROJECT_ACTIVITY);
                notification3.setIsRead(true);
                notification3.setCreatedAt(LocalDateTime.of(2026, 3, 29, 16, 6));
                notificationRepository.save(notification3);
            }
        };
    }
}
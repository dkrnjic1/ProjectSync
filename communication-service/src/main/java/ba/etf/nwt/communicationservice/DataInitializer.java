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

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(CommentRepository commentRepository,
                               NotificationRepository notificationRepository,
                               UserCacheRepository userCacheRepository,
                               ProjectCacheRepository projectCacheRepository) {
        return args -> {
            seedUserCache(userCacheRepository);
            seedProjectCache(projectCacheRepository);

            if (commentRepository.count() == 0) {
                UserCache amina = userCacheRepository.findByUserId(1L).orElseThrow();
                UserCache haris = userCacheRepository.findByUserId(2L).orElseThrow();
                UserCache lejla = userCacheRepository.findByUserId(3L).orElseThrow();
                UserCache alfa = userCacheRepository.findByUserId(4L).orElseThrow();
                UserCache sara = userCacheRepository.findByUserId(5L).orElseThrow();
                UserCache dino = userCacheRepository.findByUserId(6L).orElseThrow();
                UserCache emir = userCacheRepository.findByUserId(7L).orElseThrow();
                UserCache beta = userCacheRepository.findByUserId(8L).orElseThrow();

                createComment(commentRepository, 1L, lejla,
                        "Kickoff je zavrsen. Fokus za ovu sedmicu su catalog API, cart UI i invoice povezivanje.",
                        LocalDateTime.of(2026, 4, 3, 9, 30));

                createComment(commentRepository, 1L, haris,
                        "Backend arhitektura i gateway routing su postavljeni. Nastavljam product catalog API.",
                        LocalDateTime.of(2026, 4, 5, 15, 10));

                createComment(commentRepository, 1L, sara,
                        "Cart UI je pripremljen, ali checkout flow cekam dok se payment provider potvrdi.",
                        LocalDateTime.of(2026, 5, 12, 11, 20));

                createComment(commentRepository, 1L, alfa,
                        "Molim da majsku fakturu odvojite od payment integracije dok ne posaljemo kredencijale.",
                        LocalDateTime.of(2026, 5, 15, 13, 5));

                createComment(commentRepository, 2L, lejla,
                        "Analytics dashboard ide u drugu fazu. Treba zavrsiti reporting API prije CSV exporta.",
                        LocalDateTime.of(2026, 5, 6, 10, 45));

                createComment(commentRepository, 2L, dino,
                        "Planirao sam CSV export kao odvojeni modul nakon sto API stabilizujemo.",
                        LocalDateTime.of(2026, 5, 9, 16, 35));

                createComment(commentRepository, 2L, alfa,
                        "Dashboard izgleda dobro. CSV export nam treba za interni mjesecni izvjestaj.",
                        LocalDateTime.of(2026, 5, 10, 12, 0));

                createComment(commentRepository, 3L, emir,
                        "Support portal za Betu je zatvoren nakon acceptance testiranja.",
                        LocalDateTime.of(2026, 4, 26, 14, 40));

                createComment(commentRepository, 3L, beta,
                        "Potvrdjujemo da je novi support portal prihvacen i spreman za produkciju.",
                        LocalDateTime.of(2026, 4, 26, 15, 0));

                createComment(commentRepository, 3L, amina,
                        "Admin provjera zavrsena. Projekt je oznacen kao completed.",
                        LocalDateTime.of(2026, 4, 28, 9, 15));
            }

            if (notificationRepository.count() == 0) {
                createNotification(notificationRepository, 2L, 1L,
                        "You have been assigned task: Implement product catalog API",
                        NotificationType.TASK_ASSIGNMENT,
                        false,
                        LocalDateTime.of(2026, 5, 6, 9, 0));

                createNotification(notificationRepository, 5L, 1L,
                        "You have been assigned task: Build shopping cart UI",
                        NotificationType.TASK_ASSIGNMENT,
                        false,
                        LocalDateTime.of(2026, 5, 12, 10, 30));

                createNotification(notificationRepository, 6L, 2L,
                        "You have been assigned task: Implement CSV export",
                        NotificationType.TASK_ASSIGNMENT,
                        false,
                        LocalDateTime.of(2026, 5, 11, 8, 45));

                createNotification(notificationRepository, 3L, 1L,
                        "New client comment on MobileShop Platform: payment provider credentials are still pending.",
                        NotificationType.COMMENT,
                        true,
                        LocalDateTime.of(2026, 5, 15, 13, 6));

                createNotification(notificationRepository, 4L, 1L,
                        "Invoice for MobileShop Platform has been sent for May worklog.",
                        NotificationType.PROJECT_ACTIVITY,
                        false,
                        LocalDateTime.of(2026, 5, 15, 13, 20));

                createNotification(notificationRepository, 4L, 2L,
                        "Alfa Analytics Dashboard invoice was viewed and is waiting for CSV export confirmation.",
                        NotificationType.PROJECT_ACTIVITY,
                        true,
                        LocalDateTime.of(2026, 5, 10, 12, 10));

                createNotification(notificationRepository, 8L, 3L,
                        "Beta Support Portal Revamp is completed and invoice is marked as paid.",
                        NotificationType.PROJECT_ACTIVITY,
                        true,
                        LocalDateTime.of(2026, 4, 28, 10, 0));

                createNotification(notificationRepository, 7L, 3L,
                        "Client accepted final support portal delivery.",
                        NotificationType.COMMENT,
                        true,
                        LocalDateTime.of(2026, 4, 26, 15, 5));
            }
        };
    }

    private void seedUserCache(UserCacheRepository userCacheRepository) {
        saveUserCache(userCacheRepository, 1L, "Amina Admin", "amina@projectsync.ba");
        saveUserCache(userCacheRepository, 2L, "Haris Developer", "haris@projectsync.ba");
        saveUserCache(userCacheRepository, 3L, "Lejla Lead", "lejla@projectsync.ba");
        saveUserCache(userCacheRepository, 4L, "Firma Alfa d.o.o.", "alfa@client.ba");
        saveUserCache(userCacheRepository, 5L, "Sara Developer", "sara@projectsync.ba");
        saveUserCache(userCacheRepository, 6L, "Dino Developer", "dino@projectsync.ba");
        saveUserCache(userCacheRepository, 7L, "Emir Lead", "emir@projectsync.ba");
        saveUserCache(userCacheRepository, 8L, "Firma Beta d.o.o.", "beta@client.ba");
    }

    private void saveUserCache(UserCacheRepository userCacheRepository,
                               Long userId,
                               String fullName,
                               String email) {
        UserCache cache = userCacheRepository.findByUserId(userId)
                .orElseGet(UserCache::new);

        cache.setUserId(userId);
        cache.setFullName(fullName);
        cache.setEmail(email);

        userCacheRepository.save(cache);
    }

    private void seedProjectCache(ProjectCacheRepository projectCacheRepository) {
        saveProjectCache(projectCacheRepository, 1L,
                "MobileShop Platform", 3L, 4L, LocalDateTime.of(2026, 5, 15, 13, 20));

        saveProjectCache(projectCacheRepository, 2L,
                "Alfa Analytics Dashboard", 3L, 4L, LocalDateTime.of(2026, 5, 10, 12, 10));

        saveProjectCache(projectCacheRepository, 3L,
                "Beta Support Portal Revamp", 7L, 8L, LocalDateTime.of(2026, 4, 28, 10, 0));
    }

    private void saveProjectCache(ProjectCacheRepository projectCacheRepository,
                                  Long projectId,
                                  String name,
                                  Long ownerUserId,
                                  Long clientId,
                                  LocalDateTime cachedAt) {
        ProjectCache cache = projectCacheRepository.findByProjectId(projectId)
                .orElseGet(ProjectCache::new);

        cache.setProjectId(projectId);
        cache.setName(name);
        cache.setOwnerUserId(ownerUserId);
        cache.setClientId(clientId);
        cache.setCachedAt(cachedAt);

        projectCacheRepository.save(cache);
    }

    private void createComment(CommentRepository commentRepository,
                               Long projectId,
                               UserCache user,
                               String content,
                               LocalDateTime createdAt) {
        Comment comment = new Comment();
        comment.setProjectId(projectId);
        comment.setUserCache(user);
        comment.setContent(content);
        comment.setCreatedAt(createdAt);
        commentRepository.save(comment);
    }

    private void createNotification(NotificationRepository notificationRepository,
                                    Long userId,
                                    Long projectId,
                                    String message,
                                    NotificationType type,
                                    Boolean isRead,
                                    LocalDateTime createdAt) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setProjectId(projectId);
        notification.setMessage(message);
        notification.setType(type);
        notification.setIsRead(isRead);
        notification.setCreatedAt(createdAt);
        notificationRepository.save(notification);
    }
}
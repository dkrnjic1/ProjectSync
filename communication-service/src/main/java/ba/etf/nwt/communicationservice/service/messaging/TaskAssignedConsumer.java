package ba.etf.nwt.communicationservice.service.messaging;

import ba.etf.nwt.communicationservice.config.RabbitMQConfig;
import ba.etf.nwt.communicationservice.dto.event.NotificationCreatedEvent;
import ba.etf.nwt.communicationservice.dto.event.NotificationFailedEvent;
import ba.etf.nwt.communicationservice.dto.event.TaskAssignedEvent;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.entity.ProjectCache;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.repository.ProjectCacheRepository;
import ba.etf.nwt.communicationservice.service.UserCacheService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class TaskAssignedConsumer {

    private final NotificationRepository notificationRepository;
    private final ProjectCacheRepository projectCacheRepository;
    private final UserCacheService userCacheService;
    private final RabbitTemplate rabbitTemplate;

    @Transactional
    @RabbitListener(queues = RabbitMQConfig.TASK_ASSIGNED_QUEUE)
    public void consume(TaskAssignedEvent event) {
        try {
            System.out.println("[RabbitMQ] Received task.assigned event: " + event);

            if (event == null || event.getTaskId() == null || event.getAssignedUserId() == null) {
                throw new IllegalArgumentException("Invalid task.assigned event payload");
            }

            ensureUserCache(event.getAssignedUserId());
            ensureProjectCache(event);

            Notification notification = new Notification();
            notification.setUserId(event.getAssignedUserId());
            notification.setProjectId(event.getProjectId());
            notification.setType(NotificationType.TASK_ASSIGNMENT);
            notification.setMessage("You have been assigned task: " + event.getTaskTitle());
            notification.setIsRead(false);
            notification.setCreatedAt(LocalDateTime.now());

            Notification saved = notificationRepository.save(notification);

            System.out.println(
                    "[RabbitMQ] Notification created. notificationId="
                            + saved.getNotificationId()
                            + ", userId="
                            + saved.getUserId()
            );

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.NOTIFICATION_SUCCESS_KEY,
                    new NotificationCreatedEvent(
                            event.getTaskId(),
                            event.getAssignedUserId()
                    )
            );

        } catch (Exception ex) {
            System.err.println("[RabbitMQ] Failed to process task.assigned event: " + ex.getMessage());

            if (event != null) {
                rabbitTemplate.convertAndSend(
                        RabbitMQConfig.EXCHANGE,
                        RabbitMQConfig.NOTIFICATION_FAILED_KEY,
                        new NotificationFailedEvent(
                                event.getTaskId(),
                                event.getAssignedUserId(),
                                ex.getMessage(),
                                event.getRetryCount()
                        )
                );
            }
        }
    }

    private void ensureUserCache(Long userId) {
        userCacheService.getOrFetchUser(userId);
    }

    private void ensureProjectCache(TaskAssignedEvent event) {
        if (event.getProjectId() == null) {
            return;
        }

        ProjectCache projectCache = projectCacheRepository.findByProjectId(event.getProjectId())
                .orElseGet(ProjectCache::new);

        projectCache.setProjectId(event.getProjectId());
        projectCache.setName(
                event.getProjectName() != null && !event.getProjectName().isBlank()
                        ? event.getProjectName()
                        : "Project #" + event.getProjectId()
        );
        projectCache.setOwnerUserId(event.getOwnerUserId() != null ? event.getOwnerUserId() : 0L);
        projectCache.setClientId(event.getClientId() != null ? event.getClientId() : 0L);
        projectCache.setCachedAt(LocalDateTime.now());

        projectCacheRepository.save(projectCache);
    }
}
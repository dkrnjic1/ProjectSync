package ba.etf.nwt.communicationservice.service.messaging;

import ba.etf.nwt.communicationservice.client.ProjectServiceClient;
import ba.etf.nwt.communicationservice.client.dto.ProjectMemberDto;
import ba.etf.nwt.communicationservice.config.RabbitMQConfig;
import ba.etf.nwt.communicationservice.dto.event.ProjectStatusChangedEvent;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.service.NotificationWebSocketSender;
import ba.etf.nwt.communicationservice.service.ProjectCacheService;
import ba.etf.nwt.communicationservice.service.UserCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Consumes ProjectStatusChangedEvent (produced by project-service).
 *
 * Recipients: all assigned DEVELOPERs + project CLIENT.
 *
 * No retry needed here — project status change is a critical event.
 * If notification creation fails, the exception propagates and RabbitMQ
 * will redeliver the message according to the queue's default redelivery
 * policy (which is immediate redelivery on nack). For production you may
 * want to add a dead-letter queue, but that is outside the current scope.
 *
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ProjectStatusChangedConsumer {

    private final NotificationRepository notificationRepository;
    private final ProjectCacheService    projectCacheService;
    private final ProjectServiceClient   projectServiceClient;
    private final UserCacheService userCacheService;
    private final NotificationWebSocketSender wsSender;


    @RabbitListener(queues = RabbitMQConfig.PROJECT_STATUS_CHANGED_QUEUE)
    public void consume(ProjectStatusChangedEvent event) {

        log.info("Received ProjectStatusChangedEvent for project {} ({} → {})",
                event.getProjectId(), event.getOldStatus(), event.getNewStatus());

        projectCacheService.syncProject(event.getProjectId());

        ProjectMemberDto members = projectServiceClient.getProjectMembers(event.getProjectId());

        String message = String.format(
                "Project \"%s\" status changed from %s to %s",
                event.getProjectName(),
                event.getOldStatus(),
                event.getNewStatus()
        );

        List<Long> recipients = buildRecipients(members);
        for (Long recipientId : recipients) {
            userCacheService.getOrFetchUser(recipientId);
        }
        List<Notification> notifications = new ArrayList<>();
        for (Long recipientId : recipients) {
            Notification n = new Notification();
            n.setUserId(recipientId);
            n.setProjectId(event.getProjectId());
            n.setType(NotificationType.PROJECT_ACTIVITY);
            n.setMessage(message);
            n.setIsRead(false);
            notifications.add(n);
        }

        List<Notification> saved = notificationRepository.saveAll(notifications);

        wsSender.sendAll(saved);

        log.info("Created {} PROJECT_ACTIVITY notifications for status change on project {}",
                notifications.size(), event.getProjectId());
    }

    /**
     * Recipients for project status change: LEAD + all DEVELOPERs + CLIENT.
     * Everyone on the project should know its status changed.
     */
    private List<Long> buildRecipients(ProjectMemberDto members) {
        List<Long> recipients = new ArrayList<>();
        if (members.getClientId() != null) {
            recipients.add(members.getClientId());
        }
        if (members.getDeveloperIds() != null) {
            recipients.addAll(members.getDeveloperIds());
        }
        // Remove duplicates (e.g. if lead is also listed as a developer somehow)
        return recipients.stream().distinct().toList();
    }
}
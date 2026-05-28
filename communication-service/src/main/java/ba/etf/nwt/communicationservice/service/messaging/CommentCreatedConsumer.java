package ba.etf.nwt.communicationservice.service.messaging;

import ba.etf.nwt.communicationservice.client.ProjectServiceClient;
import ba.etf.nwt.communicationservice.client.dto.ProjectMemberDto;
import ba.etf.nwt.communicationservice.config.RabbitMQConfig;
import ba.etf.nwt.communicationservice.dto.event.CommentCreatedEvent;
import ba.etf.nwt.communicationservice.dto.event.CommentNotificationFailedEvent;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.service.NotificationWebSocketSender;
import ba.etf.nwt.communicationservice.service.ProjectCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Consumes CommentCreatedEvent (produced by communication-service itself).
 *
 * Recipients: project LEAD + all assigned DEVELOPERs on the project.
 * Excluded: comment author, project CLIENT.
 *
 * Retry policy:
 *   - On failure, publishes CommentNotificationFailedEvent to the comment
 *     failure queue, which is handled by CommentNotificationFailedConsumer.
 *   - CommentNotificationFailedConsumer re-publishes up to MAX_RETRIES times.
 *   - After MAX_RETRIES, the notification is silently dropped.
 *   - There is no compensating transaction — the comment itself is not rolled back.
 *     Notification delivery is best-effort for comments.
 *
 * Member resolution:
 *   Calls project-service GET /api/projects/{projectId}/members via Feign.
 *   This endpoint is permit-all (no user context required in async consumers).
 *   The call happens inside a try-catch so a Feign failure triggers the retry path.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CommentCreatedConsumer {

    private final NotificationRepository notificationRepository;
    private final RabbitTemplate         rabbitTemplate;
    private final ProjectCacheService    projectCacheService;
    private final ProjectServiceClient   projectServiceClient;
    private final NotificationWebSocketSender wsSender;              // ← NEW

    @RabbitListener(queues = RabbitMQConfig.COMMENT_CREATED_QUEUE)
    public void consume(CommentCreatedEvent event) {
        try {
            // Sync project cache so notification's projectCache relation resolves
            projectCacheService.syncProject(event.getProjectId());

            // Fetch all project members from project-service
            ProjectMemberDto members = projectServiceClient.getProjectMembers(event.getProjectId());

            // Build recipient list: lead + all developers, excluding the comment author
            List<Long> recipients = buildRecipients(members, event.getAuthorUserId());

            if (recipients.isEmpty()) {
                log.info("No recipients for comment notification on project {} " +
                        "(only author is a member)", event.getProjectId());
                return;
            }

            // Create one notification row per recipient
            String message = String.format(
                    "%s added a comment on project: \"%s\"",
                    event.getAuthorFullName(),
                    truncate(event.getCommentPreview(), 80)
            );

            List<Notification> notifications = new ArrayList<>();
            for (Long recipientId : recipients) {
                Notification n = new Notification();
                n.setUserId(recipientId);
                n.setProjectId(event.getProjectId());
                n.setType(NotificationType.COMMENT);
                n.setMessage(message);
                n.setIsRead(false);
                notifications.add(n);
            }

            List<Notification> saved = notificationRepository.saveAll(notifications);

            wsSender.sendAll(saved);    // ← push over WebSocket

            log.info("Created {} COMMENT notifications for comment {} on project {}",
                    notifications.size(), event.getCommentId(), event.getProjectId());

        } catch (Exception ex) {
            log.error("Failed to create COMMENT notifications for comment {} (attempt {}): {}",
                    event.getCommentId(), event.getRetryCount() + 1, ex.getMessage());

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.COMMENT_NOTIFICATION_FAILED_KEY,
                    new CommentNotificationFailedEvent(
                            event.getCommentId(),
                            event.getProjectId(),
                            event.getAuthorUserId(),
                            event.getAuthorFullName(),
                            event.getCommentPreview(),
                            ex.getMessage(),
                            event.getRetryCount()
                    )
            );
        }
    }

    /**
     * Builds the recipient list from project members, excluding:
     *   - the comment author (they don't need to be notified of their own comment)
     *   - the project client (clients are not part of internal project discussions)
     */
    private List<Long> buildRecipients(ProjectMemberDto members, Long authorUserId) {
        List<Long> recipients = new ArrayList<>();

        // Always include LEAD unless they wrote the comment
        if (!members.getOwnerUserId().equals(authorUserId)) {
            recipients.add(members.getOwnerUserId());
        }

        // Include each DEVELOPER unless they wrote the comment
        if (members.getDeveloperIds() != null) {
            for (Long devId : members.getDeveloperIds()) {
                if (!devId.equals(authorUserId)) {
                    recipients.add(devId);
                }
            }
        }

        return recipients;
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}
package ba.etf.nwt.communicationservice.service.messaging;

import ba.etf.nwt.communicationservice.config.RabbitMQConfig;
import ba.etf.nwt.communicationservice.dto.event.ClientInvoiceCommentEvent;
import ba.etf.nwt.communicationservice.dto.event.InvoiceCreatedEvent;
import ba.etf.nwt.communicationservice.dto.event.InvoiceStatusChangedEvent;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.service.NotificationWebSocketSender;
import ba.etf.nwt.communicationservice.service.ProjectCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Consumes all three PROJECT_ACTIVITY events produced by billing-service.
 *
 * ── Invoice created ──────────────────────────────────────────────────────────
 * Recipients: LEAD (ownerUserId) + CLIENT (clientId).
 * Both are carried directly in the event — no Feign call needed.
 * Message: "A new invoice has been created for project <name>"
 *
 * ── Invoice status changed ───────────────────────────────────────────────────
 * Recipients: LEAD only (ownerUserId).
 * Client changed the status — notify the lead so they know the decision.
 * Message: "Client <name> has <APPROVED|REJECTED> invoice #<id> for project <name>"
 *
 * ── Client commented on invoice ──────────────────────────────────────────────
 * Recipients: LEAD only (ownerUserId).
 * Client authored the comment — lead needs to know.
 * Message: "Client <name> left a comment on invoice #<id> for project <name>"
 *
 * All three event types are handled in a single @Component to keep billing-related
 * notification logic in one place. Split into separate classes if it grows further.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BillingEventConsumer {

    private final NotificationRepository notificationRepository;
    private final ProjectCacheService    projectCacheService;
    private final NotificationWebSocketSender wsSender;          // ← NEW

    // ── Invoice created ───────────────────────────────────────────────────────

    @RabbitListener(queues = RabbitMQConfig.INVOICE_CREATED_QUEUE)
    public void consumeInvoiceCreated(InvoiceCreatedEvent event) {

        log.info(
                "Received InvoiceCreatedEvent for invoice {} on project {}",
                event.getInvoiceId(),
                event.getProjectId()
        );

        projectCacheService.syncProject(event.getProjectId());

        String message = String.format(
                "A new invoice has been created for project \"%s\"",
                event.getProjectName()
        );

        // Notify ONLY client
        Notification notification = new Notification();

        notification.setUserId(event.getClientId());

        notification.setProjectId(event.getProjectId());

        notification.setType(NotificationType.PROJECT_ACTIVITY);

        notification.setMessage(message);

        notification.setIsRead(false);

        notificationRepository.save(notification);

        wsSender.sendAll(List.of(notification));

        log.info(
                "Created PROJECT_ACTIVITY notification for client {} on project {}",
                event.getClientId(),
                event.getProjectId()
        );
    }

    // ── Invoice status changed ─────────────────────────────────────────────────

    @RabbitListener(queues = RabbitMQConfig.INVOICE_STATUS_CHANGED_QUEUE)
    public void consumeInvoiceStatusChanged(InvoiceStatusChangedEvent event) {
        log.info("Received InvoiceStatusChangedEvent for invoice {} ({})",
                event.getInvoiceId(), event.getNewStatus());

        projectCacheService.syncProject(event.getProjectId());

        String message = String.format(
                "Client %s has %s invoice #%d for project \"%s\"",
                event.getClientFullName(),
                event.getNewStatus(),
                event.getInvoiceId(),
                event.getProjectName()
        );

        // Recipient: LEAD only
        List<Notification> saved = saveNotifications(List.of(event.getOwnerUserId()), event.getProjectId(), message);

        wsSender.sendAll(saved);    // ← push over WebSocket

        log.info("Created PROJECT_ACTIVITY notification for invoice status change " +
                "(invoice {}, lead {})", event.getInvoiceId(), event.getOwnerUserId());
    }

    // ── Client commented on invoice ───────────────────────────────────────────

    @RabbitListener(queues = RabbitMQConfig.CLIENT_INVOICE_COMMENT_QUEUE)
    public void consumeClientInvoiceComment(ClientInvoiceCommentEvent event) {
        log.info("Received ClientInvoiceCommentEvent from client {} on invoice {}",
                event.getClientUserId(), event.getInvoiceId());

        projectCacheService.syncProject(event.getProjectId());

        String message = String.format(
                "Client %s left a comment on invoice #%d for project \"%s\"",
                event.getClientFullName(),
                event.getInvoiceId(),
                event.getProjectName()
        );

        // Recipient: LEAD only
        saveNotifications(List.of(event.getOwnerUserId()), event.getProjectId(), message);

        log.info("Created PROJECT_ACTIVITY notification for client invoice comment " +
                "(invoice {}, lead {})", event.getInvoiceId(), event.getOwnerUserId());
    }

    // ── Shared helper ─────────────────────────────────────────────────────────

    private List<Notification> saveNotifications(List<Long> recipientIds, Long projectId, String message) {
        List<Notification> notifications = new ArrayList<>();
        for (Long recipientId : recipientIds) {
            Notification n = new Notification();
            n.setUserId(recipientId);
            n.setProjectId(projectId);
            n.setType(NotificationType.PROJECT_ACTIVITY);
            n.setMessage(message);
            n.setIsRead(false);
            notifications.add(n);
        }
        return notificationRepository.saveAll(notifications);
    }
}
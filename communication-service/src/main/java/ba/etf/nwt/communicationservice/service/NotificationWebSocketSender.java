package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.dto.NotificationResponseDto;
import ba.etf.nwt.communicationservice.entity.Notification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Pushes saved notifications to connected WebSocket clients in real time.
 *
 * Called by every RabbitMQ consumer immediately after
 * notificationRepository.save() / saveAll() succeeds.
 *
 * Destination per user:
 *   /user/{userId}/queue/notifications
 *
 * The frontend subscribes to /user/queue/notifications (without the userId
 * segment — Spring's UserDestinationResolver inserts it automatically based
 * on the authenticated principal set by JwtChannelInterceptor).
 *
 * Payload: NotificationWebSocketDto — a lightweight projection of
 * NotificationResponseDto that contains only what the frontend needs for
 * the popup and live list update.
 *
 * Failure policy:
 *   SimpMessagingTemplate.convertAndSendToUser() is fire-and-forget.
 *   If the user is offline, the message is silently dropped — the
 *   notification is already persisted in the DB and will appear on the
 *   next page load / manual refresh. We never let a WebSocket failure
 *   roll back or affect the RabbitMQ processing path.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationWebSocketSender {

    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Push a single saved notification to its recipient.
     * Call this after notificationRepository.save(notification).
     */
    public void send(Notification notification) {
        if (notification.getUserId() == null) return;

        NotificationPushDto dto = NotificationPushDto.from(notification);
        String userId = String.valueOf(notification.getUserId());

        try {
            messagingTemplate.convertAndSendToUser(
                    userId,
                    "/queue/notifications",
                    dto
            );
            log.warn("WS push sent to userId={} notificationId={}",
                    userId, notification.getNotificationId());
        } catch (Exception e) {
            // Never let a WS failure propagate back to the RabbitMQ consumer thread.
            log.warn("WS push failed for userId={}: {}", userId, e.getMessage());
        }
    }

    /**
     * Push a batch of saved notifications (one send per recipient).
     * Call this after notificationRepository.saveAll(notifications).
     */
    public void sendAll(List<Notification> notifications) {
        for (Notification n : notifications) {
            send(n);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Payload DTO (inner class — keeps everything in one file)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Lightweight DTO sent over WebSocket.
     * Matches the fields the frontend NotificationsPage already displays.
     */
    public record NotificationPushDto(
            Long   id,
            Long   userId,
            Long   projectId,
            String type,
            String message,
            boolean isRead
    ) {
        static NotificationPushDto from(Notification n) {
            return new NotificationPushDto(
                    n.getNotificationId(),
                    n.getUserId(),
                    n.getProjectId(),
                    n.getType() != null ? n.getType().name() : null,
                    n.getMessage(),
                    Boolean.TRUE.equals(n.getIsRead())
            );
        }
    }
}
package ba.etf.nwt.communicationservice.service.messaging;

import ba.etf.nwt.communicationservice.config.RabbitMQConfig;
import ba.etf.nwt.communicationservice.dto.event.CommentCreatedEvent;
import ba.etf.nwt.communicationservice.dto.event.CommentNotificationFailedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Handles failed comment notification attempts.
 *
 * Retry policy (mirrors the task NotificationFailedConsumer pattern):
 *   - retryCount < MAX_RETRIES: re-publishes CommentCreatedEvent with
 *     incremented retryCount so CommentCreatedConsumer tries again.
 *   - retryCount >= MAX_RETRIES: logs the final failure and drops the event.
 *     No compensating transaction — the comment is kept as-is.
 *
 * MAX_RETRIES = 3 means 3 total consumer attempts (initial + 2 retries).
 * retryCount starts at 0. Re-publish happens while retryCount < 3,
 * so the consumer is called at retryCount = 0, 1, 2 → 3 attempts total.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CommentNotificationFailedConsumer {

    private final RabbitTemplate rabbitTemplate;

    private static final int MAX_RETRIES = 3;

    @RabbitListener(queues = RabbitMQConfig.COMMENT_NOTIFICATION_FAILED_QUEUE)
    public void consume(CommentNotificationFailedEvent event) {

        log.error("COMMENT notification failed for comment {} on project {} (attempt {}/{}): {}",
                event.getCommentId(), event.getProjectId(),
                event.getRetryCount() + 1, MAX_RETRIES,
                event.getErrorMessage());

        if (event.getRetryCount() < MAX_RETRIES - 1) {
            // Still have retries left — re-queue the original event with incremented count
            log.warn("Retrying COMMENT notification for comment {} (attempt {} of {})",
                    event.getCommentId(), event.getRetryCount() + 2, MAX_RETRIES);

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.COMMENT_CREATED_KEY,
                    new CommentCreatedEvent(
                            event.getCommentId(),
                            event.getProjectId(),
                            event.getAuthorUserId(),
                            event.getAuthorFullName(),
                            event.getCommentPreview(),
                            event.getRetryCount() + 1
                    )
            );
        } else {
            // All attempts exhausted — give up silently, comment stays intact
            log.error("COMMENT notification permanently failed for comment {} on project {} " +
                            "after {} attempts. Notification dropped. Comment is unaffected.",
                    event.getCommentId(), event.getProjectId(), MAX_RETRIES);
        }
    }
}
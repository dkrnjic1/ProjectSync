package ba.etf.nwt.communicationservice.dto.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Published when comment notification creation fails.
 * Consumed by CommentNotificationFailedConsumer in communication-service.
 *
 * Separate from the task NotificationFailedEvent to keep retry logic
 * isolated — comment failures do not affect task state and have no
 * compensating transaction (comment is kept, notification silently dropped
 * after MAX_RETRIES).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CommentNotificationFailedEvent {
    private Long   commentId;
    private Long   projectId;
    private Long   authorUserId;
    private String authorFullName;
    private String commentPreview;
    private String errorMessage;
    private int    retryCount;
}

package ba.etf.nwt.communicationservice.dto.event;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Published when a comment is successfully saved.
 * Produced and consumed by communication-service (self-loop via RabbitMQ).
 *
 * retryCount tracks how many times notification creation has been attempted.
 * The consumer gives up after 3 total attempts (retryCount reaches MAX_RETRIES).
 *
 * authorUserId is excluded from recipients — comment author does not
 * receive a notification about their own comment.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CommentCreatedEvent {
    private Long   commentId;
    private Long   projectId;
    private Long   authorUserId;   // excluded from notification recipients
    private String authorFullName; // used in notification message
    private String commentPreview; // first 80 chars of content, for message body
    private int    retryCount;
}
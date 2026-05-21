package ba.etf.nwt.communicationservice.client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Returned by GET /api/projects/{projectId}/members.
 * Called by communication-service consumers (RabbitMQ) to resolve
 * notification recipients. No authorization required on this endpoint
 * because it is called from an async message consumer with no HTTP context.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectMemberDto {
    private Long       ownerUserId;
    private Long       clientId;
    private List<Long> developerIds;
}
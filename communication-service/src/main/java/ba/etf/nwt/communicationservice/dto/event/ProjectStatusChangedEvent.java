package ba.etf.nwt.communicationservice.dto.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Published by project-service when a project's status field changes.
 * Consumed by communication-service to create PROJECT_ACTIVITY notifications.
 *
 * Recipients: lead (ownerUserId) + all assigned developers + client.
 *
 * All recipient IDs are resolved inside communication-service using
 * the project cache (for ownerUserId and clientId) and a Feign call
 * to project-service for the developer list.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectStatusChangedEvent {
    private Long   projectId;
    private String projectName;
    private String oldStatus;
    private String newStatus;
    private Long   changedByUserId; // excluded from recipients if they are a developer
}
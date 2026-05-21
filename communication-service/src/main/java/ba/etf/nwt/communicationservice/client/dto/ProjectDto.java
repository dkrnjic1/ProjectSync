package ba.etf.nwt.communicationservice.client.dto;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * Minimal projection of a Project used only for authorization decisions
 * in the communication service.
 *
 * Only the fields needed for ownership checks are mapped here.
 * The communication service never displays project data — it only
 * needs to know whether the current user is allowed to access it.
 */
@Data
@AllArgsConstructor
public class ProjectDto {
    private Long projectId;
    private String name;
    private Long ownerUserId;
    private Long clientId;
}
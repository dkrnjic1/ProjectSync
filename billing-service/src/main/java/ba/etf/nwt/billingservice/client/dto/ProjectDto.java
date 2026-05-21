package ba.etf.nwt.billingservice.client.dto;

import lombok.Data;

/**
 * Minimal projection of a Project used only for authorization decisions
 * in the billing service.
 *
 * Kept intentionally slim — only the fields needed for ownership / client checks.
 */
@Data
public class ProjectDto {
    private Long id;
    private Long ownerUserId;   // the LEAD who created/owns the project
    private Long clientId;      // the CLIENT associated with the project
    private String name;
}
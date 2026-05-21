package ba.etf.nwt.billingservice.dto.event;

import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Published by billing-service when a CLIENT changes invoice status
 * (e.g. APPROVED or REJECTED via PATCH /{id}/status).
 * Consumed by communication-service to create PROJECT_ACTIVITY notifications.
 *
 * Recipients: LEAD who owns the project.
 * (Client caused the change, developers are not billing stakeholders.)
 *
 * clientFullName is passed so the notification message reads:
 * "Client <name> has APPROVED invoice #<id> for project <name>"
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceStatusChangedEvent {
    private Long   invoiceId;
    private Long   projectId;
    private String projectName;
    private Long   ownerUserId;    // LEAD — sole recipient
    private Long   clientUserId;   // CLIENT who made the change (for message context)
    private String clientFullName; // resolved from UserCache in billing-service
    private InvoiceStatus newStatus;      // "APPROVED" | "REJECTED"
}
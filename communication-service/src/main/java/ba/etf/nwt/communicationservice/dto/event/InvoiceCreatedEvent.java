package ba.etf.nwt.communicationservice.dto.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Published by billing-service when a LEAD creates a new invoice.
 * Consumed by communication-service to create PROJECT_ACTIVITY notifications.
 *
 * Recipients: LEAD who owns the project + CLIENT of the project.
 * (Developers are not notified about invoice creation — that is a
 * billing concern between the lead and client.)
 *
 * ownerUserId and clientId are included directly to avoid a Feign call
 * inside the consumer — billing-service already resolved them during
 * the authorization check (InvoiceAuthorizationService fetches the project).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceCreatedEvent {
    private Long   invoiceId;
    private Long   projectId;
    private String projectName;
    private Long   ownerUserId;  // LEAD — receives notification
    private Long   clientId;     // CLIENT — receives notification
    private Double totalAmount;
}
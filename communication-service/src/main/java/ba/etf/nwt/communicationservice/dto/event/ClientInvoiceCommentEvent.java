package ba.etf.nwt.communicationservice.dto.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Published by billing-service when a CLIENT adds a comment on an invoice.
 * Consumed by communication-service to create PROJECT_ACTIVITY notifications.
 *
 * Recipients: LEAD who owns the project.
 * (Client caused the action; developers are not billing stakeholders.)
 *
 * clientFullName is resolved from the security context (SecurityUtils) in
 * billing-service at publish time — the consumer does not need to look it up.
 * The notification message reads:
 * "Client <clientFullName> left a comment on invoice #<invoiceId>
 *  for project <projectName>"
 *
 * Note: the actual comment content is NOT stored in the notification —
 * the recipient navigates to the invoice to read it.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClientInvoiceCommentEvent {
    private Long   invoiceId;
    private Long   projectId;
    private String projectName;
    private Long   ownerUserId;    // LEAD — sole recipient
    private Long   clientUserId;   // CLIENT who commented (excluded from recipients)
    private String clientFullName; // from SecurityUtils / UserCache at publish time
}
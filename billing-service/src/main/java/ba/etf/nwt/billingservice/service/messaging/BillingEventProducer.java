package ba.etf.nwt.billingservice.service.messaging;

import ba.etf.nwt.billingservice.config.RabbitMQConfig;
import ba.etf.nwt.billingservice.dto.event.ClientInvoiceCommentEvent;
import ba.etf.nwt.billingservice.dto.event.InvoiceCreatedEvent;
import ba.etf.nwt.billingservice.dto.event.InvoiceStatusChangedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class BillingEventProducer {

    private final RabbitTemplate rabbitTemplate;

    /**
     * Published when a LEAD creates a new invoice.
     * Called from InvoiceService.createInvoice() after the invoice is saved.
     */
    public void publishInvoiceCreated(InvoiceCreatedEvent event) {
        log.info("Publishing InvoiceCreatedEvent for invoice {} on project {}",
                event.getInvoiceId(), event.getProjectId());
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.INVOICE_CREATED_KEY,
                event
        );
    }

    /**
     * Published when a CLIENT changes invoice status (APPROVED / REJECTED).
     * Called from InvoiceService.updateInvoiceStatus() after the status is saved.
     */
    public void publishInvoiceStatusChanged(InvoiceStatusChangedEvent event) {
        log.info("Publishing InvoiceStatusChangedEvent: invoice {} → {} by client {}",
                event.getInvoiceId(), event.getNewStatus(), event.getClientUserId());
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.INVOICE_STATUS_CHANGED_KEY,
                event
        );
    }

    /**
     * Published when a CLIENT adds a comment on an invoice.
     * Called from the billing-service comment flow (if comments on invoices
     * are handled there) or from a dedicated endpoint.
     */
    public void publishClientInvoiceComment(ClientInvoiceCommentEvent event) {
        log.info("Publishing ClientInvoiceCommentEvent: client {} on invoice {} project {}",
                event.getClientUserId(), event.getInvoiceId(), event.getProjectId());
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.CLIENT_INVOICE_COMMENT_KEY,
                event
        );
    }
}
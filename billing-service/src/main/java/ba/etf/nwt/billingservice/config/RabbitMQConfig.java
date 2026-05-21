package ba.etf.nwt.billingservice.config;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ configuration for the billing service.
 *
 * Billing-service is a pure PRODUCER — it publishes events and never consumes.
 * All queues declared here are consumed by communication-service.
 * RabbitMQ will deduplicate identical queue declarations across services.
 *
 * Events produced:
 *   invoice.created         — when a LEAD creates a new invoice
 *   invoice.status.changed  — when a CLIENT changes an invoice status (APPROVED/REJECTED)
 *   client.invoice.comment  — when a CLIENT adds a comment via the invoice flow
 *                             (carries userId, role, fullName so consumer can build
 *                              the message "Client <name> left a comment on invoice")
 */
@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "projectsync.exchange";

    public static final String INVOICE_CREATED_QUEUE        = "invoice.created.queue";
    public static final String INVOICE_CREATED_KEY          = "invoice.created";

    public static final String INVOICE_STATUS_CHANGED_QUEUE = "invoice.status.changed.queue";
    public static final String INVOICE_STATUS_CHANGED_KEY   = "invoice.status.changed";

    public static final String CLIENT_INVOICE_COMMENT_QUEUE = "client.invoice.comment.queue";
    public static final String CLIENT_INVOICE_COMMENT_KEY   = "client.invoice.comment";

    @Bean public TopicExchange exchange() { return new TopicExchange(EXCHANGE); }

    @Bean public Queue invoiceCreatedQueue()
    { return new Queue(INVOICE_CREATED_QUEUE); }

    @Bean public Queue invoiceStatusChangedQueue()
    { return new Queue(INVOICE_STATUS_CHANGED_QUEUE); }

    @Bean public Queue clientInvoiceCommentQueue()
    { return new Queue(CLIENT_INVOICE_COMMENT_QUEUE); }

    @Bean public Binding invoiceCreatedBinding() {
        return BindingBuilder.bind(invoiceCreatedQueue()).to(exchange()).with(INVOICE_CREATED_KEY);
    }

    @Bean public Binding invoiceStatusChangedBinding() {
        return BindingBuilder.bind(invoiceStatusChangedQueue()).to(exchange()).with(INVOICE_STATUS_CHANGED_KEY);
    }

    @Bean public Binding clientInvoiceCommentBinding() {
        return BindingBuilder.bind(clientInvoiceCommentQueue()).to(exchange()).with(CLIENT_INVOICE_COMMENT_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
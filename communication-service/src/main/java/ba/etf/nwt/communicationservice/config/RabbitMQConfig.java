package ba.etf.nwt.communicationservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ configuration for the communication service.
 *
 * All services share a single exchange: "projectsync.exchange".
 * Communication-service declares every queue it CONSUMES from.
 * Producers (project-service, billing-service) declare the same queues
 * in their own configs — RabbitMQ deduplicates identical queue declarations.
 *
 * Queues consumed by this service:
 *   task.assigned.queue           — TASK_ASSIGNED notifications
 *   project.status.changed.queue  — PROJECT_ACTIVITY: project status change
 *   comment.created.queue         — COMMENT notifications (self-produced)
 *   comment.retry.queue           — retry lane for failed comment notifications
 *   invoice.created.queue         — PROJECT_ACTIVITY: new invoice
 *   invoice.status.changed.queue  — PROJECT_ACTIVITY: invoice status changed by client
 *   client.comment.queue          — PROJECT_ACTIVITY: client commented on invoice
 *
 * Failed/success queues:
 *   notification.success.queue    — consumed by project-service (task success)
 *   notification.failed.queue     — consumed by project-service (task failure/retry)
 *   comment.notification.failed.queue — comment-specific failure, consumed here
 */
@Configuration
public class RabbitMQConfig {

    // ── Exchange ──────────────────────────────────────────────────────────────
    public static final String EXCHANGE = "projectsync.exchange";

    // ── Existing queues & keys (task flow) ────────────────────────────────────
    public static final String TASK_ASSIGNED_QUEUE        = "task.assigned.queue";
    public static final String NOTIFICATION_SUCCESS_QUEUE = "notification.success.queue";
    public static final String NOTIFICATION_FAILED_QUEUE  = "notification.failed.queue";
    public static final String TASK_ASSIGNED_KEY          = "task.assigned";
    public static final String NOTIFICATION_SUCCESS_KEY   = "notification.success";
    public static final String NOTIFICATION_FAILED_KEY    = "notification.failed";

    // ── Project status changed (project-service → communication-service) ──────
    public static final String PROJECT_STATUS_CHANGED_QUEUE = "project.status.changed.queue";
    public static final String PROJECT_STATUS_CHANGED_KEY   = "project.status.changed";

    // ── Comment created (communication-service → communication-service) ───────
    public static final String COMMENT_CREATED_QUEUE = "comment.created.queue";
    public static final String COMMENT_CREATED_KEY   = "comment.created";

    // Comment notification retry lane (separate from the task failed queue)
    public static final String COMMENT_NOTIFICATION_FAILED_QUEUE = "comment.notification.failed.queue";
    public static final String COMMENT_NOTIFICATION_FAILED_KEY   = "comment.notification.failed";

    // ── Billing events (billing-service → communication-service) ─────────────
    public static final String INVOICE_CREATED_QUEUE       = "invoice.created.queue";
    public static final String INVOICE_CREATED_KEY         = "invoice.created";

    public static final String INVOICE_STATUS_CHANGED_QUEUE = "invoice.status.changed.queue";
    public static final String INVOICE_STATUS_CHANGED_KEY   = "invoice.status.changed";

    public static final String CLIENT_INVOICE_COMMENT_QUEUE = "client.invoice.comment.queue";
    public static final String CLIENT_INVOICE_COMMENT_KEY   = "client.invoice.comment";

    // ── Exchange ──────────────────────────────────────────────────────────────

    @Bean public TopicExchange exchange() { return new TopicExchange(EXCHANGE); }

    // ── Queue beans ───────────────────────────────────────────────────────────

    @Bean public Queue taskAssignedQueue()
    { return new Queue(TASK_ASSIGNED_QUEUE); }

    @Bean public Queue notificationSuccessQueue()
    { return new Queue(NOTIFICATION_SUCCESS_QUEUE); }

    @Bean public Queue notificationFailedQueue()
    { return new Queue(NOTIFICATION_FAILED_QUEUE); }

    @Bean public Queue projectStatusChangedQueue()
    { return new Queue(PROJECT_STATUS_CHANGED_QUEUE); }

    @Bean public Queue commentCreatedQueue()
    { return new Queue(COMMENT_CREATED_QUEUE); }

    @Bean public Queue commentNotificationFailedQueue()
    { return new Queue(COMMENT_NOTIFICATION_FAILED_QUEUE); }

    @Bean public Queue invoiceCreatedQueue()
    { return new Queue(INVOICE_CREATED_QUEUE); }

    @Bean public Queue invoiceStatusChangedQueue()
    { return new Queue(INVOICE_STATUS_CHANGED_QUEUE); }

    @Bean public Queue clientInvoiceCommentQueue()
    { return new Queue(CLIENT_INVOICE_COMMENT_QUEUE); }

    // ── Bindings ──────────────────────────────────────────────────────────────

    @Bean public Binding taskAssignedBinding() {
        return BindingBuilder.bind(taskAssignedQueue()).to(exchange()).with(TASK_ASSIGNED_KEY);
    }

    @Bean public Binding notificationSuccessBinding() {
        return BindingBuilder.bind(notificationSuccessQueue()).to(exchange()).with(NOTIFICATION_SUCCESS_KEY);
    }

    @Bean public Binding notificationFailedBinding() {
        return BindingBuilder.bind(notificationFailedQueue()).to(exchange()).with(NOTIFICATION_FAILED_KEY);
    }

    @Bean public Binding projectStatusChangedBinding() {
        return BindingBuilder.bind(projectStatusChangedQueue()).to(exchange()).with(PROJECT_STATUS_CHANGED_KEY);
    }

    @Bean public Binding commentCreatedBinding() {
        return BindingBuilder.bind(commentCreatedQueue()).to(exchange()).with(COMMENT_CREATED_KEY);
    }

    @Bean public Binding commentNotificationFailedBinding() {
        return BindingBuilder.bind(commentNotificationFailedQueue()).to(exchange()).with(COMMENT_NOTIFICATION_FAILED_KEY);
    }

    @Bean public Binding invoiceCreatedBinding() {
        return BindingBuilder.bind(invoiceCreatedQueue()).to(exchange()).with(INVOICE_CREATED_KEY);
    }

    @Bean public Binding invoiceStatusChangedBinding() {
        return BindingBuilder.bind(invoiceStatusChangedQueue()).to(exchange()).with(INVOICE_STATUS_CHANGED_KEY);
    }

    @Bean public Binding clientInvoiceCommentBinding() {
        return BindingBuilder.bind(clientInvoiceCommentQueue()).to(exchange()).with(CLIENT_INVOICE_COMMENT_KEY);
    }

    // ── Converter ─────────────────────────────────────────────────────────────

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
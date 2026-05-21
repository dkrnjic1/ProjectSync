package ba.etf.nwt.projectservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // ── Exchange (single shared exchange for the whole system) ────────────────
    public static final String EXCHANGE = "projectsync.exchange";

    // ── Queues ────────────────────────────────────────────────────────────────

    // Existing
    public static final String TASK_ASSIGNED_QUEUE        = "task.assigned.queue";
    public static final String NOTIFICATION_SUCCESS_QUEUE = "notification.success.queue";
    public static final String NOTIFICATION_FAILED_QUEUE  = "notification.failed.queue";

    // New — project-service produces, communication-service consumes
    public static final String PROJECT_STATUS_CHANGED_QUEUE = "project.status.changed.queue";

    // ── Routing keys ──────────────────────────────────────────────────────────

    // Existing
    public static final String TASK_ASSIGNED_KEY        = "task.assigned";
    public static final String NOTIFICATION_SUCCESS_KEY = "notification.success";
    public static final String NOTIFICATION_FAILED_KEY  = "notification.failed";

    // New
    public static final String PROJECT_STATUS_CHANGED_KEY = "project.status.changed";

    // ── Exchange bean ─────────────────────────────────────────────────────────

    @Bean
    public TopicExchange exchange() {
        return new TopicExchange(EXCHANGE);
    }

    // ── Queue beans ───────────────────────────────────────────────────────────

    @Bean public Queue taskAssignedQueue()
    { return new Queue(TASK_ASSIGNED_QUEUE); }

    @Bean public Queue notificationSuccessQueue()
    { return new Queue(NOTIFICATION_SUCCESS_QUEUE); }

    @Bean public Queue notificationFailedQueue()
    { return new Queue(NOTIFICATION_FAILED_QUEUE); }

    @Bean public Queue projectStatusChangedQueue()
    { return new Queue(PROJECT_STATUS_CHANGED_QUEUE); }

    // ── Binding beans ─────────────────────────────────────────────────────────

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

    // ── Converter ─────────────────────────────────────────────────────────────

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
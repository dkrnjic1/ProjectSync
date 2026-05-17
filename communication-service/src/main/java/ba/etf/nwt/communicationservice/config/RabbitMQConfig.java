package ba.etf.nwt.communicationservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "projectsync.exchange";

    public static final String TASK_ASSIGNED_QUEUE = "task.assigned.queue";
    public static final String NOTIFICATION_SUCCESS_QUEUE = "notification.success.queue";
    public static final String NOTIFICATION_FAILED_QUEUE = "notification.failed.queue";

    public static final String TASK_ASSIGNED_KEY = "task.assigned";
    public static final String NOTIFICATION_SUCCESS_KEY = "notification.success";
    public static final String NOTIFICATION_FAILED_KEY = "notification.failed";

    @Bean
    public TopicExchange exchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue taskAssignedQueue() {
        return new Queue(TASK_ASSIGNED_QUEUE, true);
    }

    @Bean
    public Queue notificationSuccessQueue() {
        return new Queue(NOTIFICATION_SUCCESS_QUEUE, true);
    }

    @Bean
    public Queue notificationFailedQueue() {
        return new Queue(NOTIFICATION_FAILED_QUEUE, true);
    }

    @Bean
    public Binding taskAssignedBinding() {
        return BindingBuilder
                .bind(taskAssignedQueue())
                .to(exchange())
                .with(TASK_ASSIGNED_KEY);
    }

    @Bean
    public Binding notificationSuccessBinding() {
        return BindingBuilder
                .bind(notificationSuccessQueue())
                .to(exchange())
                .with(NOTIFICATION_SUCCESS_KEY);
    }

    @Bean
    public Binding notificationFailedBinding() {
        return BindingBuilder
                .bind(notificationFailedQueue())
                .to(exchange())
                .with(NOTIFICATION_FAILED_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(
            ConnectionFactory connectionFactory,
            MessageConverter jsonMessageConverter
    ) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(jsonMessageConverter);
        return rabbitTemplate;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter jsonMessageConverter
    ) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter);
        return factory;
    }
}
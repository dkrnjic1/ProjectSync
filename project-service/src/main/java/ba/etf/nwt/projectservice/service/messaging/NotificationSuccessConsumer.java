package ba.etf.nwt.projectservice.service.messaging;

import ba.etf.nwt.projectservice.config.RabbitMQConfig;
import ba.etf.nwt.projectservice.dto.event.NotificationCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationSuccessConsumer {

    @RabbitListener(
            queues = RabbitMQConfig.NOTIFICATION_SUCCESS_QUEUE
    )
    public void consume(NotificationCreatedEvent event) {
        /*
         * Notification success is not a task lifecycle status.
         * Before this fix, this consumer changed task.status to ASSIGNED.
         * That broke task filtering because the UI/backend expects TODO,
         * IN_PROGRESS, DONE or BLOCKED.
         */
        log.info("Notification successfully created for task {}", event.getTaskId());
    }
}
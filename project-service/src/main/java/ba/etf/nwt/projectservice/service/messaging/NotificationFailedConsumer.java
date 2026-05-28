package ba.etf.nwt.projectservice.service.messaging;

import ba.etf.nwt.projectservice.config.RabbitMQConfig;
import ba.etf.nwt.projectservice.dto.event.NotificationFailedEvent;
import ba.etf.nwt.projectservice.dto.event.TaskAssignedEvent;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationFailedConsumer {

    private final TaskRepository taskRepository;
    private final RabbitTemplate rabbitTemplate;

    private static final int MAX_RETRIES = 3;

    @RabbitListener(
            queues = RabbitMQConfig.NOTIFICATION_FAILED_QUEUE
    )
    public void consume(NotificationFailedEvent event) {
        Task task = taskRepository.findById(event.getTaskId()).orElseThrow();

        log.error("Notification creation failed for task {}", task.getTaskId());

        if (event.getRetryCount() < MAX_RETRIES) {
            log.warn("Retrying notification creation for task {}. Retry {}/{}",
                    task.getTaskId(), event.getRetryCount() + 1, MAX_RETRIES);

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.TASK_ASSIGNED_KEY,
                    new TaskAssignedEvent(
                            task.getTaskId(),
                            task.getProjectId(),
                            task.getAssignedUserId(),
                            task.getTitle(),
                            event.getRetryCount() + 1
                    )
            );

            return;
        }

        /*
         * Notification failure must not corrupt task.status.
         * Before this fix, the code changed status to OPEN, but OPEN is not
         * one of the valid task statuses used by the task screen.
         */
        log.error("Notification creation failed permanently for task {} after {} retries.",
                task.getTaskId(), MAX_RETRIES);
    }
}
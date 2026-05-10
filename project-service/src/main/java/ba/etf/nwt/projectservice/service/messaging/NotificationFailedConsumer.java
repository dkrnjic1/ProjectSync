package ba.etf.nwt.projectservice.service.messaging;

import ba.etf.nwt.projectservice.config.RabbitMQConfig;
import ba.etf.nwt.projectservice.dto.event.NotificationFailedEvent;
import ba.etf.nwt.projectservice.dto.event.TaskAssignedEvent;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificationFailedConsumer {

    private final TaskRepository taskRepository;

    private final RabbitTemplate rabbitTemplate;

    private final static int MAX_RETRIES = 3;

    @RabbitListener(
            queues = RabbitMQConfig.NOTIFICATION_FAILED_QUEUE
    )
    public void consume(NotificationFailedEvent event) {

        Task task = taskRepository.findById(event.getTaskId())
                .orElseThrow();

        // RETRY
        if (event.getRetryCount() < MAX_RETRIES) {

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

        // COMPENSATING TRANSACTION
        task.setAssignedUserId(null);

        task.setStatus("OPEN");

        taskRepository.save(task);
    }
}
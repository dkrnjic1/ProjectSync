package ba.etf.nwt.projectservice.service.messaging;

import ba.etf.nwt.projectservice.config.RabbitMQConfig;
import ba.etf.nwt.projectservice.dto.event.NotificationCreatedEvent;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationSuccessConsumer {

    private final TaskRepository taskRepository;

    @RabbitListener(
            queues = RabbitMQConfig.NOTIFICATION_SUCCESS_QUEUE
    )
    public void consume(NotificationCreatedEvent event) {

        Task task = taskRepository.findById(event.getTaskId())
                .orElseThrow();

        task.setStatus("ASSIGNED");
        log.info("Notification successfully created");
        taskRepository.save(task);
    }
}
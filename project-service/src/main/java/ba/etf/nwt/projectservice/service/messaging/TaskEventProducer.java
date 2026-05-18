package ba.etf.nwt.projectservice.service.messaging;

import ba.etf.nwt.projectservice.config.RabbitMQConfig;
import ba.etf.nwt.projectservice.dto.event.TaskAssignedEvent;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaskEventProducer {

    private final RabbitTemplate rabbitTemplate;

    public void publishTaskAssigned(TaskAssignedEvent event) {

        log.info("Publishing TaskAssignedEvent for task {}", event.getTaskId());

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.TASK_ASSIGNED_KEY,
                event
        );
    }
}

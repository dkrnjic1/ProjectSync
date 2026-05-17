package ba.etf.nwt.projectservice.service.messaging;

import ba.etf.nwt.projectservice.config.RabbitMQConfig;
import ba.etf.nwt.projectservice.dto.event.TaskAssignedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TaskEventProducer {

    private final RabbitTemplate rabbitTemplate;

    public void publishTaskAssigned(TaskAssignedEvent event) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.TASK_ASSIGNED_KEY,
                event
        );

        System.out.println("[RabbitMQ] Sent task.assigned event: " + event);
    }
}
package ba.etf.nwt.projectservice.service.messaging;

import ba.etf.nwt.projectservice.config.RabbitMQConfig;
import ba.etf.nwt.projectservice.dto.event.ProjectStatusChangedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectEventProducer {

    private final RabbitTemplate rabbitTemplate;

    /**
     * Published whenever a project's status field changes.
     * Called from ProjectService.updateProject() when the new status
     * differs from the current one.
     */
    public void publishProjectStatusChanged(ProjectStatusChangedEvent event) {
        log.info("Publishing ProjectStatusChangedEvent for project {} ({} → {})",
                event.getProjectId(), event.getOldStatus(), event.getNewStatus());
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.PROJECT_STATUS_CHANGED_KEY,
                event
        );
    }
}

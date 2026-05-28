package ba.etf.nwt.communicationservice.service.messaging;

import ba.etf.nwt.communicationservice.config.RabbitMQConfig;
import ba.etf.nwt.communicationservice.dto.event.NotificationCreatedEvent;
import ba.etf.nwt.communicationservice.dto.event.NotificationFailedEvent;
import ba.etf.nwt.communicationservice.dto.event.TaskAssignedEvent;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.service.NotificationWebSocketSender;
import ba.etf.nwt.communicationservice.service.ProjectCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class TaskAssignedConsumer {

    private final NotificationRepository notificationRepository;

    private final RabbitTemplate rabbitTemplate;
    private final ProjectCacheService projectCacheService;
    private final NotificationWebSocketSender wsSender;              // ← NEW

    @RabbitListener(
            queues = RabbitMQConfig.TASK_ASSIGNED_QUEUE
    )
    public void consume(TaskAssignedEvent event) {

        try {

            projectCacheService.syncProject(event.getProjectId());

            Notification notification = new Notification();

            notification.setUserId(event.getAssignedUserId());

            notification.setProjectId(event.getProjectId());

            notification.setType(NotificationType.TASK_ASSIGNMENT);

            notification.setMessage(
                    "You have been assigned task: "
                            + event.getTaskTitle()
            );

            notification.setIsRead(false);

            Notification saved = notificationRepository.save(notification);

            log.info("Received TaskAssignedEvent for task {}", event.getTaskId());

            wsSender.send(saved);

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.NOTIFICATION_SUCCESS_KEY,
                    new NotificationCreatedEvent(
                            event.getTaskId(),
                            event.getAssignedUserId()
                    )
            );

        } catch (Exception ex) {

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.NOTIFICATION_FAILED_KEY,
                    new NotificationFailedEvent(
                            event.getTaskId(),
                            event.getAssignedUserId(),
                            ex.getMessage(),
                            event.getRetryCount()
                    )
            );
        }
    }
}
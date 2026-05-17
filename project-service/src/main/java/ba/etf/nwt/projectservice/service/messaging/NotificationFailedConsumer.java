package ba.etf.nwt.projectservice.service.messaging;

import ba.etf.nwt.projectservice.config.RabbitMQConfig;
import ba.etf.nwt.projectservice.dto.event.NotificationFailedEvent;
import ba.etf.nwt.projectservice.dto.event.TaskAssignedEvent;
import ba.etf.nwt.projectservice.entity.Project;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.repository.ProjectRepository;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificationFailedConsumer {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final RabbitTemplate rabbitTemplate;

    private static final int MAX_RETRIES = 3;

    @RabbitListener(queues = RabbitMQConfig.NOTIFICATION_FAILED_QUEUE)
    public void consume(NotificationFailedEvent event) {

        if (event == null || event.getTaskId() == null) {
            System.err.println("[RabbitMQ] Ignoring notification.failed event because taskId is missing.");
            return;
        }

        Task task = taskRepository.findById(event.getTaskId()).orElse(null);

        if (task == null) {
            System.err.println("[RabbitMQ] Ignoring notification.failed event because task does not exist. taskId=" + event.getTaskId());
            return;
        }

        Project project = projectRepository.findById(task.getProjectId()).orElse(null);

        if (event.getRetryCount() < MAX_RETRIES) {
            System.out.println(
                    "[RabbitMQ] Retrying task assignment notification. taskId="
                            + task.getTaskId()
                            + ", retry="
                            + (event.getRetryCount() + 1)
            );

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.TASK_ASSIGNED_KEY,
                    new TaskAssignedEvent(
                            task.getTaskId(),
                            task.getProjectId(),
                            task.getAssignedUserId(),
                            task.getTitle(),
                            project != null ? project.getName() : "Project #" + task.getProjectId(),
                            project != null ? project.getOwnerUserId() : 0L,
                            project != null ? project.getClientId() : 0L,
                            event.getRetryCount() + 1
                    )
            );

            return;
        }

        System.err.println(
                "[RabbitMQ] Notification failed after max retries. Task remains assigned. taskId="
                        + task.getTaskId()
                        + ", assignedUserId="
                        + task.getAssignedUserId()
                        + ", reason="
                        + event.getReason()
        );
    }
}
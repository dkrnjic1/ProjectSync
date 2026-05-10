package ba.etf.nwt.communicationservice.dto.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskAssignedEvent {

    private Long taskId;

    private Long projectId;

    private Long assignedUserId;

    private String taskTitle;

    private int retryCount;
}

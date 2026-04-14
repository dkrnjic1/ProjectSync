package ba.etf.nwt.projectservice.dto;

import jakarta.validation.constraints.NotNull;

public class TaskDependencyCreateDto {

    @NotNull(message = "taskId is required")
    private Long taskId;

    @NotNull(message = "dependsOnTaskId is required")
    private Long dependsOnTaskId;

    public TaskDependencyCreateDto() {
    }

    public Long getTaskId() {
        return taskId;
    }

    public Long getDependsOnTaskId() {
        return dependsOnTaskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public void setDependsOnTaskId(Long dependsOnTaskId) {
        this.dependsOnTaskId = dependsOnTaskId;
    }
}
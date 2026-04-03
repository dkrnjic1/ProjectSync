package ba.etf.nwt.projectservice.dto;

public class TaskDependencyResponseDto {

    private Long dependencyId;
    private Long taskId;
    private Long dependsOnTaskId;

    public TaskDependencyResponseDto() {
    }

    public TaskDependencyResponseDto(Long dependencyId, Long taskId, Long dependsOnTaskId) {
        this.dependencyId = dependencyId;
        this.taskId = taskId;
        this.dependsOnTaskId = dependsOnTaskId;
    }

    public Long getDependencyId() {
        return dependencyId;
    }

    public void setDependencyId(Long dependencyId) {
        this.dependencyId = dependencyId;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public Long getDependsOnTaskId() {
        return dependsOnTaskId;
    }

    public void setDependsOnTaskId(Long dependsOnTaskId) {
        this.dependsOnTaskId = dependsOnTaskId;
    }
}
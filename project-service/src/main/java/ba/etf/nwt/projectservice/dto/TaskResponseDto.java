package ba.etf.nwt.projectservice.dto;

import java.util.Date;

public class TaskResponseDto {

    private Long taskId;
    private String title;
    private Long projectId;
    private Long assignedUserId;
    private Date deadline;
    private String status;
    private String description;
    private String priority;

    public TaskResponseDto() {
    }

    public TaskResponseDto(Long taskId, String title, Long projectId, Long assignedUserId,
                           Date deadline, String status, String description, String priority) {
        this.taskId = taskId;
        this.title = title;
        this.projectId = projectId;
        this.assignedUserId = assignedUserId;
        this.deadline = deadline;
        this.status = status;
        this.description = description;
        this.priority = priority;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public Long getAssignedUserId() {
        return assignedUserId;
    }

    public void setAssignedUserId(Long assignedUserId) {
        this.assignedUserId = assignedUserId;
    }

    public Date getDeadline() {
        return deadline;
    }

    public void setDeadline(Date deadline) {
        this.deadline = deadline;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }
}
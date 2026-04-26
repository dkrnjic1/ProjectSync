package ba.etf.nwt.projectservice.dto;

import java.util.Date;

public class TaskUpdateDto {

    private String title;
    private Long assignedUserId;
    private Date deadline;
    private String status;
    private String description;
    private String priority;

    public TaskUpdateDto() {
    }

    public String getTitle() {
        return title;
    }

    public Long getAssignedUserId() {
        return assignedUserId;
    }

    public Date getDeadline() {
        return deadline;
    }

    public String getStatus() {
        return status;
    }

    public String getDescription() {
        return description;
    }

    public String getPriority() {
        return priority;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setAssignedUserId(Long assignedUserId) {
        this.assignedUserId = assignedUserId;
    }

    public void setDeadline(Date deadline) {
        this.deadline = deadline;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }
}
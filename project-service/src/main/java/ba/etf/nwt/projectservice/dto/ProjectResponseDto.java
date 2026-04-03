package ba.etf.nwt.projectservice.dto;

import java.util.Date;

public class ProjectResponseDto {

    private Long projectId;
    private String name;
    private Long clientId;
    private Long ownerUserId;
    private Double budget;
    private String description;
    private Date deadline;
    private Double progressPercent;
    private String status;

    public ProjectResponseDto() {
    }

    public ProjectResponseDto(Long projectId, String name, Long clientId, Long ownerUserId,
                              Double budget, String description, Date deadline,
                              Double progressPercent, String status) {
        this.projectId = projectId;
        this.name = name;
        this.clientId = clientId;
        this.ownerUserId = ownerUserId;
        this.budget = budget;
        this.description = description;
        this.deadline = deadline;
        this.progressPercent = progressPercent;
        this.status = status;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getClientId() {
        return clientId;
    }

    public void setClientId(Long clientId) {
        this.clientId = clientId;
    }

    public Long getOwnerUserId() {
        return ownerUserId;
    }

    public void setOwnerUserId(Long ownerUserId) {
        this.ownerUserId = ownerUserId;
    }

    public Double getBudget() {
        return budget;
    }

    public void setBudget(Double budget) {
        this.budget = budget;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Date getDeadline() {
        return deadline;
    }

    public void setDeadline(Date deadline) {
        this.deadline = deadline;
    }

    public Double getProgressPercent() {
        return progressPercent;
    }

    public void setProgressPercent(Double progressPercent) {
        this.progressPercent = progressPercent;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
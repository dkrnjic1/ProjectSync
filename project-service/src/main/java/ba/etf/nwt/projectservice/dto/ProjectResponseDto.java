package ba.etf.nwt.projectservice.dto;

import java.util.Date;

public class ProjectResponseDto {

    private Long projectId;
    private String name;
    private Long clientId;
    private Long ownerUserId;
    private String ownerFullName;
    private Double budget;
    private String description;
    private Date deadline;
    private Double progressPercent;
    private String status;

    public ProjectResponseDto() {
    }

    public ProjectResponseDto(Long projectId, String name, Long clientId,
                              Long ownerUserId, String ownerFullName,
                              Double budget, String description, Date deadline,
                              Double progressPercent, String status) {
        this.projectId = projectId;
        this.name = name;
        this.clientId = clientId;
        this.ownerUserId = ownerUserId;
        this.ownerFullName = ownerFullName;
        this.budget = budget;
        this.description = description;
        this.deadline = deadline;
        this.progressPercent = progressPercent;
        this.status = status;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getName() {
        return name;
    }

    public Long getClientId() {
        return clientId;
    }

    public Long getOwnerUserId() {
        return ownerUserId;
    }

    public String getOwnerFullName() {
        return ownerFullName;
    }

    public Double getBudget() {
        return budget;
    }

    public String getDescription() {
        return description;
    }

    public Date getDeadline() {
        return deadline;
    }

    public Double getProgressPercent() {
        return progressPercent;
    }

    public String getStatus() {
        return status;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setClientId(Long clientId) {
        this.clientId = clientId;
    }

    public void setOwnerUserId(Long ownerUserId) {
        this.ownerUserId = ownerUserId;
    }

    public void setOwnerFullName(String ownerFullName) {
        this.ownerFullName = ownerFullName;
    }

    public void setBudget(Double budget) {
        this.budget = budget;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setDeadline(Date deadline) {
        this.deadline = deadline;
    }

    public void setProgressPercent(Double progressPercent) {
        this.progressPercent = progressPercent;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
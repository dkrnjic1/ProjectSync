package ba.etf.nwt.projectservice.dto;

import jakarta.validation.constraints.PositiveOrZero;

import java.util.Date;

public class ProjectUpdateDto {

    private String name;
    private Long clientId;
    private Long ownerUserId;

    @PositiveOrZero(message = "budget must be >= 0")
    private Double budget;

    private String description;
    private Date deadline;
    private Double progressPercent;
    private String status;

    public ProjectUpdateDto() {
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

    public void setName(String name) {
        this.name = name;
    }

    public void setClientId(Long clientId) {
        this.clientId = clientId;
    }

    public void setOwnerUserId(Long ownerUserId) {
        this.ownerUserId = ownerUserId;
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
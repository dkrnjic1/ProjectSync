package ba.etf.nwt.projectservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.Date;

public class ProjectCreateDto {

    @NotBlank(message = "name is required")
    private String name;

    @NotNull(message = "clientId is required")
    private Long clientId;

    @NotNull(message = "ownerUserId is required")
    private Long ownerUserId;

    @NotNull(message = "budget is required")
    @PositiveOrZero(message = "budget must be >= 0")
    private Double budget;

    private String description;

    private Date deadline;

    public ProjectCreateDto() {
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
}
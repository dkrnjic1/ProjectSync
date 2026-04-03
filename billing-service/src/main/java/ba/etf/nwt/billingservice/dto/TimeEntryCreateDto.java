package ba.etf.nwt.billingservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.Date;

public class TimeEntryCreateDto {

    @NotNull(message = "projectId is required")
    private Long projectId;

    @NotNull(message = "userId is required")
    private Long userId;

    @NotNull(message = "invoiceId is required")
    private Long invoiceId;

    @NotNull(message = "hours is required")
    @Positive(message = "hours must be positive")
    private Double hours;

    private String description;

    @NotNull(message = "workDate is required")
    private Date workDate;

    public TimeEntryCreateDto() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getInvoiceId() {
        return invoiceId;
    }

    public Double getHours() {
        return hours;
    }

    public String getDescription() {
        return description;
    }

    public Date getWorkDate() {
        return workDate;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setInvoiceId(Long invoiceId) {
        this.invoiceId = invoiceId;
    }

    public void setHours(Double hours) {
        this.hours = hours;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setWorkDate(Date workDate) {
        this.workDate = workDate;
    }
}
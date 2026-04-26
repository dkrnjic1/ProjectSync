package ba.etf.nwt.billingservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.Date;

public class InvoiceCreateDto {

    @NotNull(message = "projectId is required")
    private Long projectId;

    @NotNull(message = "issueDate is required")
    private Date issueDate;

    @NotNull(message = "hourlyRate is required")
    @Positive(message = "hourlyRate must be positive")
    private Double hourlyRate;

    @NotNull(message = "extraCosts is required")
    @PositiveOrZero(message = "extraCosts must be >= 0")
    private Double extraCosts;

    public InvoiceCreateDto() {
    }

    public Long getProjectId() {
        return projectId;
    }

    public Date getIssueDate() {
        return issueDate;
    }

    public Double getHourlyRate() {
        return hourlyRate;
    }

    public Double getExtraCosts() {
        return extraCosts;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public void setIssueDate(Date issueDate) {
        this.issueDate = issueDate;
    }

    public void setHourlyRate(Double hourlyRate) {
        this.hourlyRate = hourlyRate;
    }

    public void setExtraCosts(Double extraCosts) {
        this.extraCosts = extraCosts;
    }
}
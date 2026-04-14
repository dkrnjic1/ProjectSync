package ba.etf.nwt.billingservice.dto;

import java.util.Date;

public class TimeEntryResponseDto {

    private Long timeEntryId;
    private Long projectId;
    private Long userId;
    private Long invoiceId;
    private Double hours;
    private String description;
    private Date workDate;

    public TimeEntryResponseDto() {
    }

    public TimeEntryResponseDto(Long timeEntryId, Long projectId, Long userId,
                                Long invoiceId, Double hours, String description, Date workDate) {
        this.timeEntryId = timeEntryId;
        this.projectId = projectId;
        this.userId = userId;
        this.invoiceId = invoiceId;
        this.hours = hours;
        this.description = description;
        this.workDate = workDate;
    }

    public Long getTimeEntryId() {
        return timeEntryId;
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

    public void setTimeEntryId(Long timeEntryId) {
        this.timeEntryId = timeEntryId;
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
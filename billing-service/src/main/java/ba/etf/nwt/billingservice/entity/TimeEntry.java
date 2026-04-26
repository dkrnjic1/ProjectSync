package ba.etf.nwt.billingservice.entity;

import jakarta.persistence.*;
import java.util.Date;

@Entity
@Table(name = "time_entry")
public class TimeEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "time_entry_id")
    private Long timeEntryId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "invoice_id", nullable = false)
    private Long invoiceId;

    @Column(name = "hours", nullable = false)
    private Double hours;

    @Column(name = "description")
    private String description;

    @Column(name = "work_date", nullable = false)
    @Temporal(TemporalType.DATE)
    private Date workDate;

    public TimeEntry() {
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
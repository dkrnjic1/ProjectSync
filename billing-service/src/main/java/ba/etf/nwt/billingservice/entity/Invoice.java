package ba.etf.nwt.billingservice.entity;

import jakarta.persistence.*;
import java.util.Date;

@Entity
@Table(name = "invoice")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "issue_date", nullable = false)
    @Temporal(TemporalType.DATE)
    private Date issueDate;

    @Column(name = "total_hours", nullable = false)
    private Double totalHours;

    @Column(name = "hourly_rate", nullable = false)
    private Double hourlyRate;

    @Column(name = "extra_costs", nullable = false)
    private Double extraCosts;

    @Column(name = "total_amount", nullable = false)
    private Double totalAmount;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "client_comment")
    private String clientComment;

    public Invoice() {
    }

    public Long getInvoiceId() {
        return invoiceId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Date getIssueDate() {
        return issueDate;
    }

    public Double getTotalHours() {
        return totalHours;
    }

    public Double getHourlyRate() {
        return hourlyRate;
    }

    public Double getExtraCosts() {
        return extraCosts;
    }

    public Double getTotalAmount() {
        return totalAmount;
    }

    public String getStatus() {
        return status;
    }

    public String getClientComment() {
        return clientComment;
    }

    public void setInvoiceId(Long invoiceId) {
        this.invoiceId = invoiceId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public void setIssueDate(Date issueDate) {
        this.issueDate = issueDate;
    }

    public void setTotalHours(Double totalHours) {
        this.totalHours = totalHours;
    }

    public void setHourlyRate(Double hourlyRate) {
        this.hourlyRate = hourlyRate;
    }

    public void setExtraCosts(Double extraCosts) {
        this.extraCosts = extraCosts;
    }

    public void setTotalAmount(Double totalAmount) {
        this.totalAmount = totalAmount;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setClientComment(String clientComment) {
        this.clientComment = clientComment;
    }
}
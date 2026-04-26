package ba.etf.nwt.billingservice.dto;

import java.util.Date;

public class InvoiceResponseDto {

    private Long invoiceId;
    private Long projectId;
    private Date issueDate;
    private Double totalHours;
    private Double hourlyRate;
    private Double extraCosts;
    private Double totalAmount;
    private String status;
    private String clientComment;

    public InvoiceResponseDto() {
    }

    public InvoiceResponseDto(Long invoiceId, Long projectId, Date issueDate,
                              Double totalHours, Double hourlyRate, Double extraCosts,
                              Double totalAmount, String status, String clientComment) {
        this.invoiceId = invoiceId;
        this.projectId = projectId;
        this.issueDate = issueDate;
        this.totalHours = totalHours;
        this.hourlyRate = hourlyRate;
        this.extraCosts = extraCosts;
        this.totalAmount = totalAmount;
        this.status = status;
        this.clientComment = clientComment;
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
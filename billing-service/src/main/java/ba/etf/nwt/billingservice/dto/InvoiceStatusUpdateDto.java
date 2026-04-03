package ba.etf.nwt.billingservice.dto;

import jakarta.validation.constraints.NotBlank;

public class InvoiceStatusUpdateDto {

    @NotBlank(message = "status is required")
    private String status;

    private String clientComment;

    public InvoiceStatusUpdateDto() {
    }

    public String getStatus() {
        return status;
    }

    public String getClientComment() {
        return clientComment;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setClientComment(String clientComment) {
        this.clientComment = clientComment;
    }
}
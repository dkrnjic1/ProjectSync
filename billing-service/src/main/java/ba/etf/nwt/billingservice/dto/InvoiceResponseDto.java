package ba.etf.nwt.billingservice.dto;

import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class InvoiceResponseDto {

    private Long invoiceId;
    private Long projectId;
    private Date issueDate;
    private Double totalHours;
    private Double hourlyRate;
    private Double extraCosts;
    private Double totalAmount;
    private InvoiceStatus status;
    private String clientComment;
    private List<TimeEntryResponseDto> timeEntries;
}
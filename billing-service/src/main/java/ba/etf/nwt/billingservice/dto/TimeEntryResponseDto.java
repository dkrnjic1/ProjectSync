package ba.etf.nwt.billingservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;


@Data
@NoArgsConstructor
@AllArgsConstructor
public class TimeEntryResponseDto {

    private Long timeEntryId;
    private Long projectId;
    private Long userId;
    private Long invoiceId;
    private Double hours;
    private String description;
    private Date workDate;
}
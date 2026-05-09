package ba.etf.nwt.billingservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@NoArgsConstructor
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
}
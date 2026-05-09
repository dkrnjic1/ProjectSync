package ba.etf.nwt.billingservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@NoArgsConstructor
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
}
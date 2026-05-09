package ba.etf.nwt.billingservice.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class InvoiceUpdateDto {

    @Positive(message = "hourlyRate must be positive")
    private Double hourlyRate;

    @PositiveOrZero(message = "extraCosts must be >= 0")
    private Double extraCosts;
}
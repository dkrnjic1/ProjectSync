package ba.etf.nwt.billingservice.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public class InvoiceUpdateDto {

    @Positive(message = "hourlyRate must be positive")
    private Double hourlyRate;

    @PositiveOrZero(message = "extraCosts must be >= 0")
    private Double extraCosts;

    public InvoiceUpdateDto() {
    }

    public Double getHourlyRate() {
        return hourlyRate;
    }

    public Double getExtraCosts() {
        return extraCosts;
    }

    public void setHourlyRate(Double hourlyRate) {
        this.hourlyRate = hourlyRate;
    }

    public void setExtraCosts(Double extraCosts) {
        this.extraCosts = extraCosts;
    }
}
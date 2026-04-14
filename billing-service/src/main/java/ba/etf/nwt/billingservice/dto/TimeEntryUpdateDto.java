package ba.etf.nwt.billingservice.dto;

import jakarta.validation.constraints.Positive;

public class TimeEntryUpdateDto {

    @Positive(message = "hours must be positive")
    private Double hours;

    private String description;

    public TimeEntryUpdateDto() {
    }

    public Double getHours() {
        return hours;
    }

    public String getDescription() {
        return description;
    }

    public void setHours(Double hours) {
        this.hours = hours;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
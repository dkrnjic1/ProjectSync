package ba.etf.nwt.billingservice.dto;

import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class TimeEntryUpdateDto {

    @Positive(message = "hours must be positive")
    private Double hours;

    private String description;
}
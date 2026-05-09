package ba.etf.nwt.billingservice.dto;

import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class InvoiceStatusUpdateDto {

    @NotNull(message = "status is required")
    @Enumerated(EnumType.STRING)
    private InvoiceStatus status;

    private String clientComment;
}
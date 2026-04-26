package ba.etf.nwt.projectservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.Date;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
public class ProjectCreateDto {

    @NotBlank(message = "name is required")
    private String name;

    @NotNull(message = "clientId is required")
    private Long clientId;

    @NotNull(message = "ownerUserId is required")
    private Long ownerUserId;

    @NotNull(message = "budget is required")
    @PositiveOrZero(message = "budget must be >= 0")
    private Double budget;

    private String description;

    private Date deadline;

}
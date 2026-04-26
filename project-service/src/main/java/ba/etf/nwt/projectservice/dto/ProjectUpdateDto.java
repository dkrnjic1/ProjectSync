package ba.etf.nwt.projectservice.dto;

import jakarta.validation.constraints.PositiveOrZero;

import java.util.Date;


import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ProjectUpdateDto {

    private String name;
    private Long clientId;
    private Long ownerUserId;

    @PositiveOrZero(message = "budget must be >= 0")
    private Double budget;

    private String description;
    private Date deadline;
    private Double progressPercent;
    private String status;


}
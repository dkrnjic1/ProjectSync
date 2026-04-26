package ba.etf.nwt.projectservice.dto;

import java.util.Date;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProjectResponseDto {

    private Long projectId;
    private String name;
    private Long clientId;
    private Long ownerUserId;
    private String ownerFullName;
    private Double budget;
    private String description;
    private Date deadline;
    private Double progressPercent;
    private String status;

}
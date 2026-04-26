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
public class TaskResponseDto {

    private Long taskId;
    private String title;
    private Long projectId;
    private Long assignedUserId;
    private String assignedUserFullName;
    private Date deadline;
    private String status;
    private String description;
    private String priority;

}
package ba.etf.nwt.projectservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Date;


import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class TaskCreateDto {

    @NotBlank(message = "title is required")
    private String title;

    @NotNull(message = "projectId is required")
    private Long projectId;

    //@NotNull(message = "assignedUserId is required")
    private Long assignedUserId;

    private Date deadline;
    private String status;
    private String description;
    private String priority;

}
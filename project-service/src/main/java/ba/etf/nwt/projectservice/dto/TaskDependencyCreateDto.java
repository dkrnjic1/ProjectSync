package ba.etf.nwt.projectservice.dto;

import jakarta.validation.constraints.NotNull;



import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class TaskDependencyCreateDto {

    @NotNull(message = "taskId is required")
    private Long taskId;

    @NotNull(message = "dependsOnTaskId is required")
    private Long dependsOnTaskId;


}
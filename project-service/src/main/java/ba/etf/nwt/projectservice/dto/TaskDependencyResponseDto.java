package ba.etf.nwt.projectservice.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TaskDependencyResponseDto {

    private Long dependencyId;
    private Long taskId;
    private Long dependsOnTaskId;

}
package ba.etf.nwt.projectservice.dto;

import jakarta.validation.constraints.NotBlank;

public class TaskStatusUpdateDto {

    @NotBlank(message = "status is required")
    private String status;

    public TaskStatusUpdateDto() {
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
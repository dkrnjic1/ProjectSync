package ba.etf.nwt.userservice.dto;

import jakarta.validation.constraints.NotNull;

public class UserStatusUpdateDto {

    @NotNull(message = "active is required")
    private Boolean active;

    public UserStatusUpdateDto() {
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

}
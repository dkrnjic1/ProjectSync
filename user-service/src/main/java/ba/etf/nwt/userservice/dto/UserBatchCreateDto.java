package ba.etf.nwt.userservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public class UserBatchCreateDto {

    @NotEmpty(message = "users list must not be empty")
    @Valid
    private List<UserCreateDto> users;

    public UserBatchCreateDto() {
    }

    public List<UserCreateDto> getUsers() {
        return users;
    }

    public void setUsers(List<UserCreateDto> users) {
        this.users = users;
    }
}
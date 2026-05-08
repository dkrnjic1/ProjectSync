package ba.etf.nwt.communicationservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserServiceUserDto {

    private Long userId;
    private Long roleId;
    private String roleName;
    private String fullName;
    private String email;
    private Boolean active;
}
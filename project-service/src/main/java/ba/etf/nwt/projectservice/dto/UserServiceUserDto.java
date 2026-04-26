package ba.etf.nwt.projectservice.dto;



import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UserServiceUserDto {

    private Long userId;
    private Long roleId;
    private String roleName;
    private String fullName;
    private String email;
    private Boolean active;


}
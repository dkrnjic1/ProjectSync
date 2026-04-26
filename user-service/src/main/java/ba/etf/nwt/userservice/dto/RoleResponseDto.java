package ba.etf.nwt.userservice.dto;

public class RoleResponseDto {

    private Long roleId;
    private String name;

    public RoleResponseDto() {
    }

    public RoleResponseDto(Long roleId, String name) {
        this.roleId = roleId;
        this.name = name;
    }

    public Long getRoleId() {
        return roleId;
    }

    public void setRoleId(Long roleId) {
        this.roleId = roleId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

}
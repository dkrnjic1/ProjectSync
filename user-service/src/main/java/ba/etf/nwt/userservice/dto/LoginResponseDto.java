package ba.etf.nwt.userservice.dto;

public class LoginResponseDto {

    private String token;
    private Long userId;
    private String email;
    private String role;

    public LoginResponseDto(String token, Long userId, String email, String role) {
        this.token = token;
        this.userId = userId;
        this.email = email;
        this.role = role;
    }

    public String getToken() {
        return token;
    }

    public Long getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }
}
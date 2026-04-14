package ba.etf.nwt.communicationservice.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "user_cache")
public class UserCache {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "email")
    private String email;

    @Column(name = "active")
    private Boolean active;

    public UserCache() {
    }

    public UserCache(Long userId, String fullName, String email, Boolean active) {
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.active = active;
    }

    public Long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public Boolean getActive() {
        return active;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}
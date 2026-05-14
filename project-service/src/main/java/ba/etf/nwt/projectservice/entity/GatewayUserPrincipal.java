package ba.etf.nwt.projectservice.entity;

import lombok.Getter;

import java.security.Principal;

@Getter
public class GatewayUserPrincipal implements Principal {

    private final Long userId;
    private final String email;
    private final String role;

    public GatewayUserPrincipal(Long userId, String email, String role) {
        this.userId = userId;
        this.email  = email;
        this.role   = role;
    }

    /** Required by Principal */
    @Override
    public String getName() {
        return email;
    }
}
package ba.etf.nwt.billingservice.entity;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class GatewayUserPrincipal {

    private final Long userId;
    private final String email;
    private final String role;
}
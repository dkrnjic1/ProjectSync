package ba.etf.nwt.apigateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

//definiše osnovna sigurnosna pravila za gateway (Spring Security layer)
//uglavnom je podešen da dozvoli sve requestove (permitAll)
//jer prava sigurnost se radi u JwtAuthenticationFilter, a ne ovdje
//Tako izbjegavamo da Spring Security blokira request prije nego što naš custom JWT filter odradi posao.

//omogućava prolaz zahtjeva do custom
//JWT filtera koji implementira stvarnu autentifikaciju i autorizaciju.

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchange -> exchange
                        .pathMatchers("/api/auth/**").permitAll()
                        .anyExchange().permitAll()
                )
                .build();
    }
}
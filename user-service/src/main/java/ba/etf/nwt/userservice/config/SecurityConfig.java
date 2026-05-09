package ba.etf.nwt.userservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

//omogućava pristup autentifikacijskim endpointima i
//ne vrši dodatnu sigurnosnu provjeru, jer je sigurnost centralizovana na API Gatewayu.

//dozvoljava pristup endpointima (login, validate-token, logout)
//ne koristi Spring Security za autentifikaciju
//služi samo da Spring ne blokira requeste, tj u praski:
//user-service ne provjerava JWT za svaki request
//nego samo radi login/logout/logiku tokena

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .anyRequest().permitAll()
                );

        return http.build();
    }
}
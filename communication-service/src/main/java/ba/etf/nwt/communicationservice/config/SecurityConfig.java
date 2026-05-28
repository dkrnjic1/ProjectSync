package ba.etf.nwt.communicationservice.config;

import ba.etf.nwt.communicationservice.security.filter.GatewayHeaderAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
@EnableFeignClients
public class SecurityConfig {

    private final GatewayHeaderAuthenticationFilter gatewayFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth

                        // ── System-internal endpoints ──────────────────────────────────
                        // POST /api/notifications       — single notification (system only)
                        // POST /api/notifications/batch — batch notifications (system only)
                        //
                        // These are called by other microservices via Eureka, not by end users.
                        // They carry no X-User-Role header, so they arrive as unauthenticated.
                        // We permit them here; the gateway should additionally restrict these
                        // paths to internal network traffic only (not exposed externally).
                        .requestMatchers(HttpMethod.POST, "/api/notifications").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/notifications/batch").permitAll()
                        .requestMatchers("/ws/**").permitAll()

                        // Every other request must be authenticated
                        .anyRequest().authenticated()
                )
                .addFilterBefore(gatewayFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
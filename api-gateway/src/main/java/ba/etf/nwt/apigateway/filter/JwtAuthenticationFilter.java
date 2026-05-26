package ba.etf.nwt.apigateway.filter;

import ba.etf.nwt.apigateway.util.JwtUtil;
import io.jsonwebtoken.Claims;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class JwtAuthenticationFilter implements GlobalFilter {

    private final JwtUtil jwtUtil;
    private final WebClient webClient;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, WebClient.Builder webClientBuilder) {
        this.jwtUtil = jwtUtil;
        this.webClient = webClientBuilder.baseUrl("http://user-service").build();
    }


    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // Allow login without authentication
        if (path.equals("/api/auth/login") ||
                path.equals("/actuator/health") ||
                path.startsWith("/actuator") ||
                path.equals("/api/users/health/ready") ||
                path.startsWith("/health")) {
            return chain.filter(exchange);
        }

        // Allow register if you have it (optional)
        // if (path.equals("/api/auth/register")) return chain.filter(exchange);

        String authHeader = exchange.getRequest().getHeaders().getFirst("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String token = authHeader.substring(7);

        Claims claims;

        // STEP 1: Validate signature + expiration locally using RSA public key
        try {
            claims = jwtUtil.validateTokenAndGetClaims(token);
        } catch (Exception e) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        // STEP 2: Call user-service ONLY to check revoked_tokens blacklist
        return webClient.get()
                .uri("/api/auth/validate-token")
                .header("Authorization", authHeader)
                .retrieve()
                .bodyToMono(TokenValidationResponse.class)
                .flatMap(response -> {

                    if (response == null || !response.isValid()) {
                        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                        return exchange.getResponse().setComplete();
                    }

                    String email = claims.getSubject();
                    String role = claims.get("role", String.class);

                    Object userIdObj = claims.get("userId");
                    String userId = String.valueOf(userIdObj);

                    ServerWebExchange mutatedExchange = exchange.mutate()
                            .request(builder -> builder
                                    .header("X-User-Email", email)
                                    .header("X-User-Role", role)
                                    .header("X-User-Id", userId)
                            )
                            .build();

                    return chain.filter(mutatedExchange);
                })
                .onErrorResume(e -> {
                    exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                    return exchange.getResponse().setComplete();
                });
    }

    public static class TokenValidationResponse {
        private boolean valid;

        public TokenValidationResponse() {
        }

        public boolean isValid() {
            return valid;
        }

        public void setValid(boolean valid) {
            this.valid = valid;
        }
    }
}
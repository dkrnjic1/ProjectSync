package ba.etf.nwt.communicationservice.security.websocket;

import ba.etf.nwt.communicationservice.security.JwtKeyProvider;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import java.util.Map;

/**
 * Validates the JWT token passed as ?token= query parameter during the
 * WebSocket/SockJS handshake.
 *
 * On success: stores userId, role, and email in the WebSocket session
 * attributes map. JwtChannelInterceptor reads these on the STOMP CONNECT.
 *
 * On failure: returns false which aborts the handshake with 401.
 *
 * NOTE: This class replicates the JWT validation that the API Gateway does
 * for HTTP requests. For WebSocket the frontend bypasses the gateway and
 * connects directly to the communication-service port, so the service must
 * validate the token itself.
 *
 * The secret must match the one used to sign tokens in the user-service.
 * Add to communication-service application.properties:
 *   jwt.secret=<same-secret-as-user-service>
 *
 * If your user-service uses RSA (public/private key), replace the HMAC
 * logic below with Jwts.parserBuilder().setSigningKey(publicKey) and
 * inject the public key instead of the secret string.
 */
@Component
@Slf4j
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    private final JwtKeyProvider jwtKeyProvider;

    public JwtHandshakeInterceptor(JwtKeyProvider jwtKeyProvider) {
        this.jwtKeyProvider = jwtKeyProvider;
    }


    @Override
    public boolean beforeHandshake(
            ServerHttpRequest  request,
            ServerHttpResponse response,
            WebSocketHandler   handler,
            Map<String, Object> attributes
    ) {
        String query = request.getURI().getQuery();

        if (query == null || !query.contains("token=")) {
            log.warn("WebSocket handshake rejected: no token query parameter");
            return false;
        }

        // Extract token value from query string (handles token= anywhere in query)
        String token = extractTokenFromQuery(query);

        if (token == null || token.isBlank()) {
            log.warn("WebSocket handshake rejected: empty token");
            return false;
        }

        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(jwtKeyProvider.getPublicKey())                    .build()
                    .parseClaimsJws(token)
                    .getBody();

            // Store identity in session so JwtChannelInterceptor can read it
            // without re-parsing the token on every STOMP frame.
            Object userIdObj = claims.get("userId");
            String userId    = String.valueOf(userIdObj);
            String role      = claims.get("role", String.class);
            String email     = claims.getSubject();

            attributes.put("userId", userId);
            attributes.put("role",   role);
            attributes.put("email",  email);

            log.info("WebSocket handshake accepted for userId={} role={}", userId, role);
            return true;

        } catch (Exception e) {
            log.warn("WebSocket handshake rejected: invalid token — {}", e.getMessage());
            return false;
        }
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest  request,
            ServerHttpResponse response,
            WebSocketHandler   handler,
            Exception          exception
    ) {
        // Nothing to do after handshake
    }

    /**
     * Parses ?token=<value> from the raw query string.
     * Handles cases where token is first, last, or in the middle of the query.
     */
    private String extractTokenFromQuery(String query) {
        for (String param : query.split("&")) {
            if (param.startsWith("token=")) {
                return param.substring("token=".length());
            }
        }
        return null;
    }
}
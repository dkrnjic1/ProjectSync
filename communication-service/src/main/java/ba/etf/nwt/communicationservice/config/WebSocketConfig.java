package ba.etf.nwt.communicationservice.config;

import ba.etf.nwt.communicationservice.security.websocket.JwtHandshakeInterceptor;
import ba.etf.nwt.communicationservice.security.websocket.JwtChannelInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket configuration for real-time notification delivery.
 *
 * Architecture:
 *   - SockJS endpoint: /ws  (SockJS fallback for browsers that block raw WS)
 *   - STOMP broker prefix: /topic, /queue
 *   - Application destination prefix: /app
 *   - Per-user queue: /user/{userId}/queue/notifications
 *
 * Authentication:
 *   - JwtHandshakeInterceptor validates the ?token= query param during
 *     the HTTP handshake and stores userId in the WS session attributes.
 *   - JwtChannelInterceptor reads those attributes on CONNECT and sets
 *     the Spring Security principal so convertAndSendToUser() works.
 *
 * Frontend connects to:
 *   ws://localhost:<communication-service-port>/ws?token=<jwt>
 *
 * Frontend subscribes to:
 *   /user/queue/notifications   (Spring translates to /user/{userId}/queue/notifications)
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtHandshakeInterceptor jwtHandshakeInterceptor;
    private final JwtChannelInterceptor   jwtChannelInterceptor;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry
                .addEndpoint("/ws")
                // Allow the Vite dev server and any production origin.
                // Tighten this in production to your exact frontend domain.
                .setAllowedOriginPatterns("*")
                .addInterceptors(jwtHandshakeInterceptor)
                .withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Simple in-memory broker for /topic (broadcast) and /queue (per-user)
        registry.enableSimpleBroker("/topic", "/queue");
        // Prefix for messages routed to @MessageMapping methods (not used here
        // but required by convention)
        registry.setApplicationDestinationPrefixes("/app");
        // Enables /user/{userId}/queue/... routing
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        // Wire the channel interceptor so every STOMP CONNECT frame is
        // authenticated and the principal is set for the session lifetime.
        registration.interceptors(jwtChannelInterceptor);
    }
    
}
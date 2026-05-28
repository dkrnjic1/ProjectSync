package ba.etf.nwt.communicationservice.security.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Map;

/**
 * STOMP channel interceptor that runs on every inbound message.
 *
 * On STOMP CONNECT:
 *   Reads userId from the WebSocket session attributes (put there by
 *   JwtHandshakeInterceptor) and sets it as the Spring Security principal
 *   for the session.
 *
 * This principal is what Spring uses to route messages sent with
 * messagingTemplate.convertAndSendToUser(userId, ...) to the correct
 * subscriber — it must equal the userId string the frontend uses as
 * the username when subscribing.
 *
 * All subsequent STOMP frames in the same session inherit the principal
 * that was set on CONNECT, so we only act on CONNECT here.
 */
@Component
@Slf4j
public class JwtChannelInterceptor implements ChannelInterceptor {

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null) return message;

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            Map<String, Object> sessionAttributes = accessor.getSessionAttributes();

            if (sessionAttributes == null) {
                log.warn("STOMP CONNECT: no session attributes — handshake may have failed");
                return message;
            }

            String userId = (String) sessionAttributes.get("userId");

            if (userId != null) {
                // Set the principal to the userId string.
                // convertAndSendToUser(userId, ...) uses principal.getName()
                // to resolve the destination, so the name must be the userId.
                accessor.setUser(new UserPrincipal(userId));
                log.info("STOMP CONNECT: principal set to userId={}", userId);
            } else {
                log.warn("STOMP CONNECT: userId not found in session attributes");
            }
        }

        return message;
    }

    /**
     * Minimal Principal implementation that uses the userId string as name.
     * Spring's UserDestinationResolver calls getName() to build the
     * per-user queue path: /user/{name}/queue/notifications.
     */
    private record UserPrincipal(String userId) implements Principal {
        @Override
        public String getName() {
            return userId;
        }
    }
}
package ba.etf.nwt.communicationservice.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Propagates the gateway-forwarded user headers on all outbound Feign calls
 * made by the communication service.
 *
 * When CommentAuthorizationService calls project-service to verify project
 * visibility, the outbound request must carry:
 *   X-User-Id, X-User-Email, X-User-Role
 *
 * Without this interceptor, the project-service would receive a request
 * with no user identity headers, treat it as unauthenticated, and return 401,
 * breaking all comment authorization checks.
 *
 * This is identical in structure to FeignSecurityConfig in the billing service.
 * If a shared-security module is introduced later, consolidate both there.
 */
@Configuration
public class FeignSecurityConfig {

    @Bean
    public RequestInterceptor gatewayHeaderForwardingInterceptor() {
        return new GatewayHeaderForwardingInterceptor();
    }

    private static class GatewayHeaderForwardingInterceptor implements RequestInterceptor {

        private static final String[] HEADERS_TO_FORWARD = {
                "X-User-Id",
                "X-User-Email",
                "X-User-Role"
        };

        @Override
        public void apply(RequestTemplate template) {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();

            if (attrs == null) return;

            HttpServletRequest request = attrs.getRequest();

            for (String header : HEADERS_TO_FORWARD) {
                String value = request.getHeader(header);
                if (value != null) {
                    template.header(header, value);
                }
            }
        }
    }
}
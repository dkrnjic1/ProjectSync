package ba.etf.nwt.billingservice.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Propagates the gateway-forwarded user headers on all outbound Feign calls.
 *
 * When the billing service calls the project-service, it must forward:
 *   X-User-Id, X-User-Email, X-User-Role
 *
 * This ensures the project-service applies the correct visibility rules
 * for the current user (e.g. a DEVELOPER can only see their projects).
 *
 * Without this, Feign calls arrive at project-service with no user headers
 * and are rejected as unauthenticated.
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
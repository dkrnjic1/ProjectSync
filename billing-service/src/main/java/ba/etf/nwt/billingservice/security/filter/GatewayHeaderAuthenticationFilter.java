package ba.etf.nwt.billingservice.security.filter;

import ba.etf.nwt.billingservice.entity.GatewayUserPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
@Component
public class GatewayHeaderAuthenticationFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        System.out.println("=== GATEWAY FILTER HIT ===");

        String userId = request.getHeader("X-User-Id");
        String email = request.getHeader("X-User-Email");
        String role = request.getHeader("X-User-Role");

        System.out.println("X-User-Id = " + userId);
        System.out.println("X-User-Email = " + email);
        System.out.println("X-User-Role = " + role);

        if (userId != null && role != null) {

            List<GrantedAuthority> authorities = List.of(
                    new SimpleGrantedAuthority("ROLE_" + role)
            );

            GatewayUserPrincipal principal =
                    new GatewayUserPrincipal(
                            Long.parseLong(userId),
                            email,
                            role
                    );

            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            authorities
                    );

            SecurityContextHolder.getContext()
                    .setAuthentication(auth);

            System.out.println("AUTHENTICATION SET");
        } else {
            System.out.println("HEADERS MISSING");
        }

        filterChain.doFilter(request, response);
    }
}
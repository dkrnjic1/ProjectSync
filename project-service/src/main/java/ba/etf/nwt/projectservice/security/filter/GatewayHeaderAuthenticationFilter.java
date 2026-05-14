package ba.etf.nwt.projectservice.security.filter;

import ba.etf.nwt.projectservice.entity.GatewayUserPrincipal;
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

/**
 * Reads the forwarded user headers set by the API Gateway and builds
 * a Spring Security Authentication from them.
 *
 * Headers expected:
 *   X-User-Id    — numeric user id
 *   X-User-Email — user's email address
 *   X-User-Role  — one of: ADMIN | LEAD | DEVELOPER | CLIENT
 *
 * If the headers are absent the filter chain continues unauthenticated
 * (the gateway should have already rejected such requests with 401).
 */
@Component
public class GatewayHeaderAuthenticationFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest  request,
            HttpServletResponse response,
            FilterChain         filterChain
    ) throws ServletException, IOException {

        String userId = request.getHeader("X-User-Id");
        String email  = request.getHeader("X-User-Email");
        String role   = request.getHeader("X-User-Role");

        if (userId != null && role != null) {

            List<GrantedAuthority> authorities = List.of(
                    new SimpleGrantedAuthority("ROLE_" + role)
            );

            GatewayUserPrincipal principal = new GatewayUserPrincipal(
                    Long.parseLong(userId),
                    email,
                    role
            );

            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(principal, null, authorities);

            SecurityContextHolder.getContext().setAuthentication(auth);
        }

        filterChain.doFilter(request, response);
    }
}
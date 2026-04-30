package ba.etf.nwt.userservice;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Component
public class InstanceInfoFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletResponse httpResponse = (HttpServletResponse) response;

        int port = request.getLocalPort();
        String ip = request.getLocalAddr();
        httpResponse.addHeader("X-Instance-IP", ip);
        httpResponse.addHeader("X-Instance-Port", String.valueOf(port));

        chain.doFilter(request, response);
        System.out.println("Handled by: " + ip + ":" + port);
    }
}

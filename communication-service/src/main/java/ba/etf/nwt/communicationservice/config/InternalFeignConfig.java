package ba.etf.nwt.communicationservice.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InternalFeignConfig {

    @Bean
    public RequestInterceptor internalAuthInterceptor() {
        return template -> {
            template.header("X-Internal-Request", "true");
        };
    }
}

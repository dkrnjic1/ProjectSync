package ba.etf.nwt.communicationservice.config;

import ba.etf.nwt.userservice.InstanceInfoFilter;
import jakarta.servlet.Filter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

@Configuration
public class FilterConfig {

    @Bean
    public FilterRegistrationBean<Filter> instanceInfoFilter() {
        FilterRegistrationBean<Filter> registrationBean = new FilterRegistrationBean<>();

        registrationBean.setFilter(new InstanceInfoFilter());
        registrationBean.addUrlPatterns("/*"); // apply to all endpoints
        registrationBean.setOrder(1); // optional, execution order

        return registrationBean;
    }
}
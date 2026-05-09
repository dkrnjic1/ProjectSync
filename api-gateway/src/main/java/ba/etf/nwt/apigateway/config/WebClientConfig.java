package ba.etf.nwt.apigateway.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

//Konfiguriše WebClient.Builder bean koji gateway koristi za komunikaciju sa user-service.
//@LoadBalanced omogućava korištenje Eureka naziva servisa (user-service) umjesto direktnog URL-a.

@Configuration
public class WebClientConfig {

    @Bean
    @LoadBalanced
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }
}
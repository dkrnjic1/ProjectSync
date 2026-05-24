package ba.etf.nwt.communicationservice;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Component
@Profile("!default")
public class LoadTestRunner {

    private final RestTemplate restTemplate;

    public LoadTestRunner(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void runTest() {

        Map<String, Integer> results = new HashMap<>();
        long startTime = System.currentTimeMillis();

        for (int i = 0; i < 100; i++) {

            var response = restTemplate.getForEntity(
                    "http://user-service/api/users/1",
                    String.class
            );

            String ip = response.getHeaders().getFirst("X-Instance-IP");
            String port = response.getHeaders().getFirst("X-Instance-Port");
            String instance = ip + ":" + port;

            results.put(instance, results.getOrDefault(instance, 0) + 1);
        }

        long endTime = System.currentTimeMillis();

        System.out.println("Load balancing results per instance:");
        results.forEach((instance, count) ->
                System.out.println("Instance (port " + instance + "): " + count + " requests")
        );

        System.out.println("Total time: " + (endTime - startTime) + " ms");
    }
}
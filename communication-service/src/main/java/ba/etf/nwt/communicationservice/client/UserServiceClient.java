package ba.etf.nwt.communicationservice.client;

import ba.etf.nwt.communicationservice.dto.UserServiceUserDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class UserServiceClient {

    private final RestTemplate restTemplate;

    @Value("http://user-service/api/users")
    private String userServiceUrl;

    public UserServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public UserServiceUserDto getUserById(Long userId) {
        String url = userServiceUrl + "/" + userId;
        return restTemplate.getForObject(url, UserServiceUserDto.class);
    }
}
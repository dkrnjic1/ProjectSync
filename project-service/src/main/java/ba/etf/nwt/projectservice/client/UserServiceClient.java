package ba.etf.nwt.projectservice.client;

import ba.etf.nwt.projectservice.dto.UserServiceUserDto;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class UserServiceClient {

    private final RestTemplate restTemplate;

    @Value("${userservice.url}")
    private String userServiceUrl;

    public UserServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public UserServiceUserDto getUserById(Long userId) {
        try {
            String url = userServiceUrl + "/" + userId;
            return restTemplate.getForObject(url, UserServiceUserDto.class);
        } catch (Exception e) {
            throw new ResourceNotFoundException("User with id " + userId + " not found in user-service");
        }
    }
}
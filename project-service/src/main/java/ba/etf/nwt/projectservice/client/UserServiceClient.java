package ba.etf.nwt.projectservice.client;

import ba.etf.nwt.projectservice.dto.UserServiceUserDto;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.exception.UserServiceUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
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

        String url = userServiceUrl + "/" + userId;

        try {
            return restTemplate.getForObject(url, UserServiceUserDto.class);

        } catch (HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("User with id " + userId + " not found in user-service");

        } catch (HttpClientErrorException e) {
            throw new UserServiceUnavailableException(
                    "Client error while calling user-service: " + e.getStatusCode()
            );

        } catch (HttpServerErrorException e) {
            throw new UserServiceUnavailableException(
                    "User-service returned server error: " + e.getStatusCode()
            );

        } catch (ResourceAccessException e) {
            throw new UserServiceUnavailableException(
                    "User-service is unavailable (timeout or connection error)"
            );
        }
    }
}
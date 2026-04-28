package ba.etf.nwt.projectservice.client;

import ba.etf.nwt.projectservice.dto.UserServiceUserDto;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.exception.UserServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceClientTest {

    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private UserServiceClient userServiceClient;

    private final String BASE_URL = "http://user-service/users";

    @BeforeEach
    void setUp() {
        org.springframework.test.util.ReflectionTestUtils.setField(
                userServiceClient,
                "userServiceUrl",
                BASE_URL
        );
    }

    @Test
    void shouldReturnUser_whenServiceReturnsOk() {

        UserServiceUserDto dto = new UserServiceUserDto();
        dto.setUserId(1L);
        dto.setFullName("John Doe");
        dto.setEmail("john@mail.com");
        dto.setActive(true);

        when(restTemplate.getForObject(
                BASE_URL + "/1",
                UserServiceUserDto.class
        )).thenReturn(dto);

        UserServiceUserDto result = userServiceClient.getUserById(1L);

        assertNotNull(result);
        assertEquals("John Doe", result.getFullName());
    }

    @Test
    void shouldThrowResourceNotFound_when404Occurs() {

        when(restTemplate.getForObject(anyString(), eq(UserServiceUserDto.class)))
                .thenThrow(HttpClientErrorException.NotFound.class);

        assertThrows(ResourceNotFoundException.class,
                () -> userServiceClient.getUserById(1L));
    }

    @Test
    void shouldThrowUnavailable_whenClientErrorOccurs() {

        when(restTemplate.getForObject(anyString(), eq(UserServiceUserDto.class)))
                .thenThrow(HttpClientErrorException.class);

        assertThrows(UserServiceUnavailableException.class,
                () -> userServiceClient.getUserById(1L));
    }

    @Test
    void shouldThrowUnavailable_whenServerErrorOccurs() {

        when(restTemplate.getForObject(anyString(), eq(UserServiceUserDto.class)))
                .thenThrow(HttpServerErrorException.class);

        assertThrows(UserServiceUnavailableException.class,
                () -> userServiceClient.getUserById(1L));
    }

    @Test
    void shouldThrowUnavailable_whenTimeoutOccurs() {

        when(restTemplate.getForObject(anyString(), eq(UserServiceUserDto.class)))
                .thenThrow(ResourceAccessException.class);

        assertThrows(UserServiceUnavailableException.class,
                () -> userServiceClient.getUserById(1L));
    }
}
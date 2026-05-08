package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.client.UserServiceClient;
import ba.etf.nwt.communicationservice.dto.UserServiceUserDto;
import ba.etf.nwt.communicationservice.exception.ResourceNotFoundException;
import ba.etf.nwt.communicationservice.exception.UserServiceUnavailableException;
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

    @Test
    void shouldReturnUser_whenGetUserByIdIsSuccessful() {
        UserServiceUserDto dto = new UserServiceUserDto();
        dto.setUserId(1L);
        dto.setFullName("John Doe");

        when(restTemplate.getForObject(anyString(), eq(UserServiceUserDto.class)))
                .thenReturn(dto);

        UserServiceUserDto result = userServiceClient.getUserById(1L);

        assertEquals("John Doe", result.getFullName());
    }

    @Test
    void shouldThrowNotFoundException_whenUserDoesNotExist() {
        when(restTemplate.getForObject(anyString(), eq(UserServiceUserDto.class)))
                .thenThrow(HttpClientErrorException.NotFound.class);

        assertThrows(ResourceNotFoundException.class,
                () -> userServiceClient.getUserById(1L));
    }

    @Test
    void shouldThrowUnavailableException_onClientError() {
        when(restTemplate.getForObject(anyString(), eq(UserServiceUserDto.class)))
                .thenThrow(HttpClientErrorException.class);

        assertThrows(UserServiceUnavailableException.class,
                () -> userServiceClient.getUserById(1L));
    }

    @Test
    void shouldThrowUnavailableException_onServerError() {
        when(restTemplate.getForObject(anyString(), eq(UserServiceUserDto.class)))
                .thenThrow(HttpServerErrorException.class);

        assertThrows(UserServiceUnavailableException.class,
                () -> userServiceClient.getUserById(1L));
    }

    @Test
    void shouldThrowUnavailableException_onTimeout() {
        when(restTemplate.getForObject(anyString(), eq(UserServiceUserDto.class)))
                .thenThrow(ResourceAccessException.class);

        assertThrows(UserServiceUnavailableException.class,
                () -> userServiceClient.getUserById(1L));
    }
}
package ba.etf.nwt.projectservice.service;

import ba.etf.nwt.projectservice.client.UserServiceClient;
import ba.etf.nwt.projectservice.dto.UserServiceUserDto;
import ba.etf.nwt.projectservice.entity.UserCache;
import ba.etf.nwt.projectservice.exception.UserServiceUnavailableException;
import ba.etf.nwt.projectservice.repository.UserCacheRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserCacheServiceTest {

    @Mock
    private UserCacheRepository userCacheRepository;

    @Mock
    private UserServiceClient userServiceClient;

    @InjectMocks
    private UserCacheService userCacheService;

    @Test
    void shouldReturnCachedUser_whenExistsInDb() {

        UserCache cached = new UserCache();
        cached.setUserId(1L);
        cached.setFullName("Cached User");
        cached.setEmail("cache@mail.com");
        cached.setActive(true);

        when(userCacheRepository.findByUserId(1L))
                .thenReturn(Optional.of(cached));

        UserCache result = userCacheService.getOrFetchUser(1L);

        assertEquals("Cached User", result.getFullName());
        verify(userServiceClient, never()).getUserById(any());
    }

    @Test
    void shouldFetchFromUserService_whenNotCached() {

        when(userCacheRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        UserServiceUserDto dto = new UserServiceUserDto();
        dto.setUserId(1L);
        dto.setFullName("New User");
        dto.setEmail("new@mail.com");
        dto.setActive(true);

        when(userServiceClient.getUserById(1L)).thenReturn(dto);

        when(userCacheRepository.save(any(UserCache.class)))
                .thenAnswer(i -> i.getArgument(0));

        UserCache result = userCacheService.getOrFetchUser(1L);

        assertEquals("New User", result.getFullName());
        verify(userServiceClient, times(1)).getUserById(1L);
    }

    @Test
    void shouldReturnFullNameFromCache() {

        UserCache cache = new UserCache();
        cache.setUserId(1L);
        cache.setFullName("Test Name");

        when(userCacheRepository.findByUserId(1L))
                .thenReturn(Optional.of(cache));

        String result = userCacheService.getUserFullName(1L);

        assertEquals("Test Name", result);
    }

    @Test
    void shouldHandleUnavailableServiceInRefresh() {

        when(userServiceClient.getUserById(1L))
                .thenThrow(new UserServiceUnavailableException("down"));

        // ne smije baciti exception
        assertDoesNotThrow(() -> userCacheService.refreshUser(1L));
    }

    @Test
    void shouldReturnFallback_whenServiceFails() {

        when(userServiceClient.getUserById(1L))
                .thenThrow(new UserServiceUnavailableException("down"));

        when(userCacheRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        String result = userCacheService.getUserFullNameSafe(1L);

        assertEquals("Unknown User", result);
    }
}
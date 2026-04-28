package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.client.UserServiceClient;
import ba.etf.nwt.communicationservice.dto.UserServiceUserDto;
import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.repository.UserCacheRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UserCacheServiceTest {

    @Mock
    private UserCacheRepository userCacheRepository;

    @Mock
    private UserServiceClient userServiceClient;

    @InjectMocks
    private UserCacheService userCacheService;

    @Test
    void whenUserNotCached_thenFetchFromUserService() {

        Long userId = 1L;

        UserServiceUserDto dto = new UserServiceUserDto();
        dto.setUserId(userId);
        dto.setFullName("John Doe");
        dto.setEmail("john@test.com");
        dto.setActive(true);

        when(userCacheRepository.findByUserId(userId))
                .thenReturn(Optional.empty());

        when(userServiceClient.getUserById(userId))
                .thenReturn(dto);

        UserCache saved = new UserCache();
        saved.setUserId(userId);
        saved.setFullName("John Doe");
        saved.setEmail("john@test.com");
        saved.setActive(true);

        when(userCacheRepository.save(any(UserCache.class)))
                .thenReturn(saved);

        UserCache result = userCacheService.getOrFetchUser(userId);

        assertEquals("John Doe", result.getFullName());
        verify(userServiceClient, times(1)).getUserById(userId);
    }

    @Test
    void whenUserCached_thenReturnFromCache() {

        Long userId = 1L;

        UserCache cache = new UserCache();
        cache.setUserId(userId);
        cache.setFullName("Cached User");

        when(userCacheRepository.findByUserId(userId))
                .thenReturn(Optional.of(cache));

        UserCache result = userCacheService.getOrFetchUser(userId);

        assertEquals("Cached User", result.getFullName());
        verify(userServiceClient, never()).getUserById(anyLong());
    }
}
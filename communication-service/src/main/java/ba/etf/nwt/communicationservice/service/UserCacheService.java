package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.client.UserServiceClient;
import ba.etf.nwt.communicationservice.dto.UserServiceUserDto;
import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.exception.UserServiceUnavailableException;
import ba.etf.nwt.communicationservice.repository.UserCacheRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Transactional
public class UserCacheService {

    private final UserCacheRepository userCacheRepository;
    private final UserServiceClient userServiceClient;

    public UserCacheService(UserCacheRepository userCacheRepository,
                            UserServiceClient userServiceClient) {
        this.userCacheRepository = userCacheRepository;
        this.userServiceClient = userServiceClient;
    }

    public UserCache getOrFetchUser(Long userId) {

        return userCacheRepository.findByUserId(userId)
                .orElseGet(() -> {
                    UserServiceUserDto userDto = userServiceClient.getUserById(userId);

                    UserCache cache = new UserCache();
                    cache.setUserId(userDto.getUserId());
                    cache.setFullName(userDto.getFullName());
                    cache.setEmail(userDto.getEmail());
                    cache.setActive(userDto.getActive());

                    return userCacheRepository.save(cache);
                });
    }

    public String getUserFullName(Long userId) {
        return getOrFetchUser(userId).getFullName();
    }

    public List<UserCache> getAllCachedUsers() {
        return userCacheRepository.findAll();
    }

    // ======== FALLBACK ENABLED VERSION ========
    public void refreshUser(Long userId) {

        UserServiceUserDto userDto;

        try {
            userDto = userServiceClient.getUserById(userId);

        } catch (UserServiceUnavailableException e) {
            System.err.println("[UserCacheService] User-service unavailable during refresh for user "
                    + userId + ": " + e.getMessage());
            return; // fallback: NE RUŠI SYNC
        }

        UserCache cache = userCacheRepository.findByUserId(userId)
                .orElseGet(() -> new UserCache(
                        userId,
                        userDto.getFullName(),
                        userDto.getEmail(),
                        userDto.getActive()
                ));

        cache.setFullName(userDto.getFullName());
        cache.setEmail(userDto.getEmail());
        cache.setActive(userDto.getActive());

        userCacheRepository.save(cache);
    }

    // ======== SAFE VERSION (cache fallback) ========
    public String getUserFullNameSafe(Long userId) {

        try {
            return getUserFullName(userId);

        } catch (UserServiceUnavailableException e) {

            return userCacheRepository.findByUserId(userId)
                    .map(UserCache::getFullName)
                    .orElse("Unknown User");

        } catch (Exception e) {
            return "Unknown User";
        }
    }
}
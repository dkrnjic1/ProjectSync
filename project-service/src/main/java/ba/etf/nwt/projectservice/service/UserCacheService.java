package ba.etf.nwt.projectservice.service;

import ba.etf.nwt.projectservice.client.UserServiceClient;
import ba.etf.nwt.projectservice.dto.UserServiceUserDto;
import ba.etf.nwt.projectservice.entity.UserCache;
import ba.etf.nwt.projectservice.repository.UserCacheRepository;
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
        UserCache cache = getOrFetchUser(userId);
        return cache.getFullName();
    }

    public List<UserCache> getAllCachedUsers() {
        return userCacheRepository.findAll();
    }

    public void refreshUser(Long userId) {

        UserServiceUserDto userDto = userServiceClient.getUserById(userId);

        UserCache cache = userCacheRepository.findByUserId(userId)
                .orElseGet(() -> new UserCache(userId, userDto.getFullName(),
                        userDto.getEmail(), userDto.getActive()));

        cache.setFullName(userDto.getFullName());
        cache.setEmail(userDto.getEmail());
        cache.setActive(userDto.getActive());

        userCacheRepository.save(cache);
    }

    public String getUserFullNameSafe(Long userId) {
        try {
            return getUserFullName(userId);
        } catch (Exception e) {
            return "Unknown User";
        }
    }
}
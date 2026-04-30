package ba.etf.nwt.communicationservice.scheduler;

import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.repository.UserCacheRepository;
import ba.etf.nwt.communicationservice.service.UserCacheService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import jakarta.transaction.Transactional;
import java.util.List;

@Component
public class UserCacheSyncScheduler {

    private final UserCacheService userCacheService;
    private final UserCacheRepository userCacheRepository;
    private static final Logger log = LoggerFactory.getLogger(UserCacheSyncScheduler.class);

    public UserCacheSyncScheduler(UserCacheService userCacheService, UserCacheRepository userCacheRepository) {
        this.userCacheService = userCacheService;
        this.userCacheRepository = userCacheRepository;
    }

    @Scheduled(fixedDelayString = "${usercache.sync.delay:120000}")
    public void syncUserCache() {
        System.out.println("[UserCacheSync] Starting periodic user cache sync...");

        List<UserCache> cachedUsers = userCacheService.getAllCachedUsers();

        for (UserCache user : cachedUsers) {
            try {
                userCacheService.refreshUser(user.getUserId());
            } catch (Exception e) {
                System.err.println("[UserCacheSync] Failed to refresh user " + user.getUserId()
                        + ": " + e.getMessage());
            }
        }

        System.out.println("[UserCacheSync] Finished periodic user cache sync.");
    }
    @Transactional
    public void cacheUserIfAbsent(Long userId) {
        if (userCacheRepository.findByUserId(userId).isPresent()) {
            return;
        }
        UserCache user = userCacheService.getOrFetchUser(userId);

        log.info("Cached new user userId={}", user.getUserId());
    }
}
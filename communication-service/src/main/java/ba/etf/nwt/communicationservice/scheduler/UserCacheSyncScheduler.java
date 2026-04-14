package ba.etf.nwt.communicationservice.scheduler;

import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.service.UserCacheService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class UserCacheSyncScheduler {

    private final UserCacheService userCacheService;

    public UserCacheSyncScheduler(UserCacheService userCacheService) {
        this.userCacheService = userCacheService;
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
}
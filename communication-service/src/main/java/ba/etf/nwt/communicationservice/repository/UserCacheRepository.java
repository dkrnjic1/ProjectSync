package ba.etf.nwt.communicationservice.repository;

import ba.etf.nwt.communicationservice.entity.UserCache;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserCacheRepository extends JpaRepository<UserCache, Long> {

    Optional<UserCache> findByUserId(Long userId);

    boolean existsByUserId(Long userId);
}
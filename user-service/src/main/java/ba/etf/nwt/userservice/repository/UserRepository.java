package ba.etf.nwt.userservice.repository;

import ba.etf.nwt.userservice.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
}
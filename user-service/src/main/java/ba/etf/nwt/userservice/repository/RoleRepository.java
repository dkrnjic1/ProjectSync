package ba.etf.nwt.userservice.repository;

import ba.etf.nwt.userservice.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {
}
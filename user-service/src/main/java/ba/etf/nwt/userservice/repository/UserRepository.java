package ba.etf.nwt.userservice.repository;

import ba.etf.nwt.userservice.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    @EntityGraph(attributePaths = {"role"})
    List<User> findAll();

    @EntityGraph(attributePaths = {"role"})
    Page<User> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"role"})
    Optional<User> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"role"})
    List<User> findByActive(Boolean active);

    @EntityGraph(attributePaths = {"role"})
    List<User> findByRole_RoleId(Long roleId);

    @EntityGraph(attributePaths = {"role"})
    List<User> findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(String fullName, String email);

    @EntityGraph(attributePaths = {"role"})
    Optional<User> findByEmail(String email);
}
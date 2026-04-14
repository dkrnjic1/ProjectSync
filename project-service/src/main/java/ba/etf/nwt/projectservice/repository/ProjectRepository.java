package ba.etf.nwt.projectservice.repository;

import ba.etf.nwt.projectservice.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findByClientId(Long clientId);

    List<Project> findByOwnerUserId(Long ownerUserId);
}
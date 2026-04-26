package ba.etf.nwt.projectservice.repository;

import ba.etf.nwt.projectservice.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findByClientId(Long clientId);

    List<Project> findByOwnerUserId(Long ownerUserId);


    @Query("SELECT p FROM Project p WHERE p.status = 'ACTIVE'")
    List<Project> findAllActiveProjects();

    @Query("SELECT p FROM Project p WHERE p.progressPercent >= 100")
    List<Project> findCompletedProjects();

    @Query("""
        SELECT p FROM Project p
        WHERE LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
    """)
    List<Project> searchByName(String keyword);
}
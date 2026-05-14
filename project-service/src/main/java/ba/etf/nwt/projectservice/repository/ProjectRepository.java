package ba.etf.nwt.projectservice.repository;

import ba.etf.nwt.projectservice.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    // ── Already used by existing service methods ──────────────────────────────

    List<Project> findByClientId(Long clientId);

    List<Project> findByOwnerUserId(Long ownerUserId);

    @Query("SELECT p FROM Project p WHERE LOWER(p.status) = 'active'")
    List<Project> findAllActiveProjects();

    @Query("SELECT p FROM Project p WHERE LOWER(p.status) = 'completed'")
    List<Project> findCompletedProjects();

    @Query("SELECT p FROM Project p WHERE LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<Project> searchByName(@Param("keyword") String keyword);

    // ── New: paginated overloads ───────────────────────────────────────────────

    /**
     * Used by GET / for LEAD — paginated list of own projects.
     */
    Page<Project> findByOwnerUserId(Long ownerUserId, Pageable pageable);

    /**
     * Used by GET / for DEVELOPER — projects where they have at least one assigned task.
     * DISTINCT prevents duplicate rows when a developer has multiple tasks on one project.
     */
    @Query("""
            SELECT DISTINCT p FROM Project p
            JOIN Task t ON t.projectId = p.projectId
            WHERE t.assignedUserId = :userId
            """)
    Page<Project> findByAssignedDeveloper(@Param("userId") Long userId, Pageable pageable);

    // ── New: scoped active/completed ──────────────────────────────────────────

    /**
     * GET /active for LEAD.
     */
    @Query("SELECT p FROM Project p WHERE p.ownerUserId = :ownerUserId AND LOWER(p.status) = 'active'")
    List<Project> findActiveByOwnerUserId(@Param("ownerUserId") Long ownerUserId);

    /**
     * GET /active for DEVELOPER.
     */
    @Query("""
            SELECT DISTINCT p FROM Project p
            JOIN Task t ON t.projectId = p.projectId
            WHERE t.assignedUserId = :userId AND LOWER(p.status) = 'active'
            """)
    List<Project> findActiveByAssignedDeveloper(@Param("userId") Long userId);

    /**
     * GET /completed for LEAD.
     */
    @Query("SELECT p FROM Project p WHERE p.ownerUserId = :ownerUserId AND LOWER(p.status) = 'completed'")
    List<Project> findCompletedByOwnerUserId(@Param("ownerUserId") Long ownerUserId);

    /**
     * GET /completed for DEVELOPER.
     */
    @Query("""
            SELECT DISTINCT p FROM Project p
            JOIN Task t ON t.projectId = p.projectId
            WHERE t.assignedUserId = :userId AND LOWER(p.status) = 'completed'
            """)
    List<Project> findCompletedByAssignedDeveloper(@Param("userId") Long userId);

    // ── New: scoped search ────────────────────────────────────────────────────

    /**
     * GET /search for LEAD — keyword search within own projects only.
     */
    @Query("""
            SELECT p FROM Project p
            WHERE p.ownerUserId = :ownerUserId
              AND LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
            """)
    List<Project> searchByNameAndOwner(@Param("keyword") String keyword,
                                       @Param("ownerUserId") Long ownerUserId);

    /**
     * GET /search for DEVELOPER — keyword search within assigned projects only.
     */
    @Query("""
            SELECT DISTINCT p FROM Project p
            JOIN Task t ON t.projectId = p.projectId
            WHERE t.assignedUserId = :userId
              AND LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
            """)
    List<Project> searchByNameForDeveloper(@Param("keyword") String keyword,
                                           @Param("userId") Long userId);

    // ── New: billing-service Feign endpoints (IDs only) ───────────────────────

    /**
     * Returns only project IDs for a LEAD — used by billing-service Feign client.
     * Returning Long directly avoids loading full entities.
     */
    @Query("SELECT p.projectId FROM Project p WHERE p.ownerUserId = :ownerUserId")
    List<Long> findProjectIdsByOwnerUserId(@Param("ownerUserId") Long ownerUserId);

    /**
     * Returns only project IDs for a DEVELOPER — used by billing-service Feign client.
     */
    @Query("""
            SELECT DISTINCT t.projectId FROM Task t
            WHERE t.assignedUserId = :userId
            """)
    List<Long> findProjectIdsByAssignedDeveloper(@Param("userId") Long userId);

    /**
     * Returns only project IDs for a CLIENT — used by billing-service Feign client.
     */
    @Query("SELECT p.projectId FROM Project p WHERE p.clientId = :clientId")
    List<Long> findProjectIdsByClientId(@Param("clientId") Long clientId);
}
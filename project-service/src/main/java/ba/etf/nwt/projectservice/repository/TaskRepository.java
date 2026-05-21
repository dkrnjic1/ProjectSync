package ba.etf.nwt.projectservice.repository;

import ba.etf.nwt.projectservice.entity.Task;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    // ── Already used by existing service methods ──────────────────────────────

    List<Task> findByProjectId(Long projectId);

    @Query("SELECT t FROM Task t WHERE t.deadline < CURRENT_DATE AND LOWER(t.status) <> 'done'")
    List<Task> findOverdueTasks();

    @Query("SELECT t FROM Task t WHERE LOWER(t.status) = 'done'")
    List<Task> findAllCompletedTasks();

    List<Task> findByProjectIdAndStatus(Long projectId, String status);

    // ── New: used by ProjectAuthorizationService ──────────────────────────────

    /**
     * Checks whether a developer has at least one task on a project.
     * Used to verify developer visibility for project/task/invoice reads.
     */
    boolean existsByProjectIdAndAssignedUserId(Long projectId, Long assignedUserId);

    // ── New: used by TaskController GET / ────────────────────────────────────

    /**
     * GET / for DEVELOPER — paginated list of their assigned tasks.
     */
    Page<Task> findByAssignedUserId(Long assignedUserId, Pageable pageable);

    /**
     * GET / for LEAD — paginated list of tasks on projects they own.
     */
    @Query("""
            SELECT t FROM Task t
            JOIN Project p ON t.projectId = p.projectId
            WHERE p.ownerUserId = :ownerUserId
            """)
    Page<Task> findByProjectOwnerUserId(@Param("ownerUserId") Long ownerUserId, Pageable pageable);

    // ── New: used by TaskController GET /project/{projectId} for DEVELOPER ────

    /**
     * Within a project, only the tasks assigned to this developer.
     */
    List<Task> findByProjectIdAndAssignedUserId(Long projectId, Long assignedUserId);

    // ── New: used by TaskController GET /completed ────────────────────────────

    /**
     * GET /completed for DEVELOPER.
     */
    @Query("SELECT t FROM Task t WHERE t.assignedUserId = :userId AND LOWER(t.status) = 'done'")
    List<Task> findCompletedByAssignedUser(@Param("userId") Long userId);

    /**
     * GET /completed for LEAD.
     */
    @Query("""
            SELECT t FROM Task t
            JOIN Project p ON t.projectId = p.projectId
            WHERE p.ownerUserId = :ownerUserId AND LOWER(t.status) = 'done'
            """)
    List<Task> findCompletedByProjectOwner(@Param("ownerUserId") Long ownerUserId);

    // ── New: used by TaskController GET /overdue ──────────────────────────────

    /**
     * GET /overdue for DEVELOPER.
     */
    @Query("""
            SELECT t FROM Task t
            WHERE t.assignedUserId = :userId
              AND t.deadline < CURRENT_DATE
              AND LOWER(t.status) <> 'done'
            """)
    List<Task> findOverdueByAssignedUser(@Param("userId") Long userId);

    /**
     * GET /overdue for LEAD.
     */
    @Query("""
            SELECT t FROM Task t
            JOIN Project p ON t.projectId = p.projectId
            WHERE p.ownerUserId = :ownerUserId
              AND t.deadline < CURRENT_DATE
              AND LOWER(t.status) <> 'done'
            """)
    List<Task> findOverdueByProjectOwner(@Param("ownerUserId") Long ownerUserId);

    // ── New: used by TaskController GET /project/{projectId}/status/{status} ──

    /**
     * GET /project/{projectId}/status/{status} for DEVELOPER.
     */
    List<Task> findByProjectIdAndStatusAndAssignedUserId(Long projectId,
                                                         String status,
                                                         Long assignedUserId);
    /**
     * Returns distinct userIds of all developers assigned to any task on the project.
     * Used by the /members endpoint to build notification recipient lists.
     */
    @Query("SELECT DISTINCT t.assignedUserId FROM Task t WHERE t.projectId = :projectId")
    List<Long> findDistinctAssignedUserIdsByProjectId(@Param("projectId") Long projectId);
}
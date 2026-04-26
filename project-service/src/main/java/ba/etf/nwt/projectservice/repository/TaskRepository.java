package ba.etf.nwt.projectservice.repository;

import ba.etf.nwt.projectservice.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByProjectId(Long projectId);

    List<Task> findByAssignedUserId(Long userId);

    // ---------------- CUSTOM QUERY ----------------

    @Query("SELECT t FROM Task t WHERE t.status = 'DONE'")
    List<Task> findAllCompletedTasks();

    @Query("""
        SELECT t FROM Task t
        WHERE t.deadline < CURRENT_DATE
        AND UPPER(t.status) <> 'DONE'
    """)
    List<Task> findOverdueTasks();

    @Query("""
        SELECT t FROM Task t
        WHERE t.projectId = :projectId
        AND t.status = :status
    """)
    List<Task> findByProjectIdAndStatus(Long projectId, String status);
}
package ba.etf.nwt.projectservice.security;

import ba.etf.nwt.projectservice.entity.Project;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.repository.ProjectRepository;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Centralises all security/ownership decisions for the project service.
 *
 * Design rules:
 *  - ADMIN       → always allowed
 *  - LEAD        → allowed only on resources whose project.ownerUserId == currentUserId()
 *  - DEVELOPER   → read access to projects/tasks where they have an assigned task;
 *                  can only mutate (status/comment) tasks assigned to them
 *  - CLIENT      → read access to projects where project.clientId == currentUserId()
 *
 * Methods return void and throw 403 on failure so controllers stay clean.
 */
@Service
@RequiredArgsConstructor
public class ProjectAuthorizationService {

    private final ProjectRepository projectRepository;
    private final TaskRepository    taskRepository;

    // ─── Project checks ───────────────────────────────────────────────────────

    /**
     * Read a single project — all roles allowed but filtered by visibility.
     */
    public void assertCanReadProject(Long projectId) {
        if (SecurityUtils.isAdmin()) return;

        Project project = loadProject(projectId);

        if (SecurityUtils.isLead()) {
            assertIsProjectOwner(project);
            return;
        }
        if (SecurityUtils.isDeveloper()) {
            assertHasTaskOnProject(projectId);
            return;
        }
        if (SecurityUtils.isClient()) {
            assertIsProjectClient(project);
            return;
        }
        throw forbidden();
    }

    /**
     * Create a project — ADMIN or LEAD only.
     */
    public void assertCanCreateProject() {
        if (SecurityUtils.isAdmin() || SecurityUtils.isLead()) return;
        throw forbidden();
    }

    /**
     * Full update of a project — ADMIN or the LEAD who owns it.
     */
    public void assertCanModifyProject(Long projectId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isLead()) {
            assertIsProjectOwner(loadProject(projectId));
            return;
        }
        throw forbidden();
    }

    /**
     * Delete a project — ADMIN only.
     */
    public void assertCanDeleteProject() {
        if (SecurityUtils.isAdmin()) return;
        throw forbidden();
    }

    /**
     * GET /projects/owner/{ownerUserId} — ADMIN or the LEAD themselves.
     */
    public void assertCanListByOwner(Long ownerUserId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isLead() && SecurityUtils.isCurrentUser(ownerUserId)) return;
        throw forbidden();
    }

    /**
     * GET /projects/client/{clientId} — ADMIN or the CLIENT themselves.
     */
    public void assertCanListByClient(Long clientId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isClient() && SecurityUtils.isCurrentUser(clientId)) return;
        throw forbidden();
    }

    // ─── Task checks ──────────────────────────────────────────────────────────

    /**
     * Read a single task — all roles but filtered by visibility.
     */
    public void assertCanReadTask(Long taskId) {
        if (SecurityUtils.isAdmin()) return;

        Task task = loadTask(taskId);

        if (SecurityUtils.isLead()) {
            assertIsProjectOwnerByProjectId(task.getProjectId());
            return;
        }
        if (SecurityUtils.isDeveloper()) {
            // Developer sees tasks assigned to them
            if (!SecurityUtils.isCurrentUser(task.getAssignedUserId())) throw forbidden();
            return;
        }
        if (SecurityUtils.isClient()) {
            Project project = loadProject(task.getProjectId());
            assertIsProjectClient(project);
            return;
        }
        throw forbidden();
    }

    /**
     * Create a task (single or batch) — ADMIN or the LEAD who owns the project.
     */
    public void assertCanCreateTask(Long projectId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isLead()) {
            assertIsProjectOwnerByProjectId(projectId);
            return;
        }
        throw forbidden();
    }

    /**
     * Full update of a task — ADMIN or the LEAD who owns the project.
     */
    public void assertCanModifyTask(Long taskId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isLead()) {
            Task task = loadTask(taskId);
            assertIsProjectOwnerByProjectId(task.getProjectId());
            return;
        }
        throw forbidden();
    }

    /**
     * PATCH /{id}/status — ADMIN, owning LEAD, or the DEVELOPER assigned to the task.
     */
    public void assertCanUpdateTaskStatus(Long taskId) {
        if (SecurityUtils.isAdmin()) return;

        Task task = loadTask(taskId);

        if (SecurityUtils.isLead()) {
            assertIsProjectOwnerByProjectId(task.getProjectId());
            return;
        }
        if (SecurityUtils.isDeveloper()) {
            if (!SecurityUtils.isCurrentUser(task.getAssignedUserId())) throw forbidden();
            return;
        }
        throw forbidden();
    }

    /**
     * Delete a task — ADMIN only.
     */
    public void assertCanDeleteTask() {
        if (SecurityUtils.isAdmin()) return;
        throw forbidden();
    }

    // ─── Shared read lists ────────────────────────────────────────────────────

    /**
     * Returns the current user's id when they are a DEVELOPER so the repository
     * can filter tasks by assignedUserId. Returns null for ADMIN/LEAD (see all).
     * Throws 403 for CLIENT (no task list access).
     */
    public Long resolveTaskListFilter() {
        if (SecurityUtils.isAdmin()) return null;           // no filter — sees all
        if (SecurityUtils.isLead())  return null;           // filtered at project level in query
        if (SecurityUtils.isDeveloper()) return SecurityUtils.currentUserId();
        if (SecurityUtils.isClient()) throw forbidden();    // clients don't browse task lists
        throw forbidden();
    }

    /**
     * Returns ownerUserId filter for project list queries:
     *  - ADMIN      → null (all projects)
     *  - LEAD       → currentUserId (only own projects)
     *  - DEVELOPER  → null (repository joins on assigned tasks instead)
     *  - CLIENT     → throws — use resolveClientIdFilter instead
     */
    public Long resolveProjectOwnerFilter() {
        if (SecurityUtils.isAdmin())    return null;
        if (SecurityUtils.isLead())     return SecurityUtils.currentUserId();
        if (SecurityUtils.isDeveloper()) return null;  // handled by hasTaskOnProject join
        throw forbidden();
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private void assertIsProjectOwner(Project project) {
        if (!SecurityUtils.isCurrentUser(project.getOwnerUserId())) throw forbidden();
    }

    private void assertIsProjectOwnerByProjectId(Long projectId) {
        assertIsProjectOwner(loadProject(projectId));
    }

    private void assertIsProjectClient(Project project) {
        if (!SecurityUtils.isCurrentUser(project.getClientId())) throw forbidden();
    }

    private void assertHasTaskOnProject(Long projectId) {
        boolean assigned = taskRepository.existsByProjectIdAndAssignedUserId(
                projectId, SecurityUtils.currentUserId());
        if (!assigned) throw forbidden();
    }

    private Project loadProject(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Project not found: " + projectId));
    }

    private Task loadTask(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Task not found: " + taskId));
    }

    private ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN,
                "You do not have permission to perform this action");
    }
}
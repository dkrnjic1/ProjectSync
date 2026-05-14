package ba.etf.nwt.projectservice.controller;

import ba.etf.nwt.projectservice.dto.TaskCreateDto;
import ba.etf.nwt.projectservice.dto.TaskResponseDto;
import ba.etf.nwt.projectservice.dto.TaskStatusUpdateDto;
import ba.etf.nwt.projectservice.dto.TaskUpdateDto;
import ba.etf.nwt.projectservice.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import ba.etf.nwt.projectservice.security.ProjectAuthorizationService;
import ba.etf.nwt.projectservice.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService                taskService;
    private final ProjectAuthorizationService authz;

    /**
     * GET /api/tasks
     *
     * ADMIN      → all tasks
     * LEAD       → tasks belonging to projects they own
     * DEVELOPER  → only tasks assigned to them
     * CLIENT     → forbidden (they see task progress via project endpoints)
     */
    @GetMapping
    public Page<TaskResponseDto> getAllTasks(Pageable pageable) {
        if (SecurityUtils.isAdmin()) {
            return taskService.getAllTasks(pageable);
        }
        if (SecurityUtils.isLead()) {
            return taskService.getTasksByProjectOwner(SecurityUtils.currentUserId(), pageable);
        }
        if (SecurityUtils.isDeveloper()) {
            return taskService.getTasksByAssignedUser(SecurityUtils.currentUserId(), pageable);
        }
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN);
    }

    /**
     * GET /api/tasks/{id}
     * ADMIN, owning LEAD, assigned DEVELOPER, or CLIENT of the project.
     */
    @GetMapping("/{id}")
    public TaskResponseDto getTaskById(@PathVariable Long id) {
        authz.assertCanReadTask(id);
        return taskService.getTaskById(id);
    }

    /**
     * GET /api/tasks/project/{projectId}
     * ADMIN → all tasks; LEAD if they own the project; DEVELOPER if assigned to project;
     * CLIENT if their project.
     */
    @GetMapping("/project/{projectId}")
    public List<TaskResponseDto> getTasksByProject(@PathVariable Long projectId) {
        // Reuse the project read check — if you can see the project you can see its task list
        authz.assertCanReadProject(projectId);
        if (SecurityUtils.isDeveloper()) {
            // Developer only sees their own tasks within the project
            return taskService.getTasksByProjectIdAndAssignedUser(
                    projectId, SecurityUtils.currentUserId());
        }
        return taskService.getTasksByProjectId(projectId);
    }

    /**
     * POST /api/tasks
     * ADMIN or the LEAD who owns the project specified in the dto.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponseDto createTask(@Valid @RequestBody TaskCreateDto dto) {
        authz.assertCanCreateTask(dto.getProjectId());
        return taskService.createTask(dto);
    }

    /**
     * POST /api/tasks/batch
     * ADMIN or LEAD — all tasks in the batch must belong to the same project
     * (the service layer should enforce this; we check the first item's projectId here).
     */
    @PostMapping("/batch")
    @ResponseStatus(HttpStatus.CREATED)
    public List<TaskResponseDto> createTasksBatch(@Valid @RequestBody List<TaskCreateDto> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Batch cannot be empty");
        }
        // All tasks are assumed to belong to one project; validate the first entry.
        // The service layer should validate that all projectIds are consistent.
        authz.assertCanCreateTask(dtos.get(0).getProjectId());
        return taskService.createTasksBatch(dtos);
    }

    /**
     * PUT /api/tasks/{id}
     * ADMIN or the LEAD who owns the project this task belongs to.
     */
    @PutMapping("/{id}")
    public TaskResponseDto updateTask(
            @PathVariable Long id,
            @Valid @RequestBody TaskUpdateDto dto) {
        authz.assertCanModifyTask(id);
        return taskService.updateTask(id, dto);
    }

    /**
     * PATCH /api/tasks/{id}/status
     * ADMIN, owning LEAD, or the DEVELOPER assigned to this task.
     */
    @PatchMapping("/{id}/status")
    public TaskResponseDto updateTaskStatus(
            @PathVariable Long id,
            @Valid @RequestBody TaskStatusUpdateDto dto) {
        authz.assertCanUpdateTaskStatus(id);
        return taskService.updateTaskStatus(id, dto);
    }

    /**
     * DELETE /api/tasks/{id}
     * ADMIN only.
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTask(@PathVariable Long id) {
        authz.assertCanDeleteTask();
        taskService.deleteTask(id);
    }

    /**
     * GET /api/tasks/completed
     * Scoped by role — same visibility rules as GET /.
     */
    @GetMapping("/completed")
    public List<TaskResponseDto> getCompletedTasks() {
        if (SecurityUtils.isAdmin()) {
            return taskService.getCompletedTasks();
        }
        if (SecurityUtils.isLead()) {
            return taskService.getCompletedTasksByProjectOwner(SecurityUtils.currentUserId());
        }
        if (SecurityUtils.isDeveloper()) {
            return taskService.getCompletedTasksByAssignedUser(SecurityUtils.currentUserId());
        }
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN);
    }

    /**
     * GET /api/tasks/overdue
     * Same scoping as /completed.
     */
    @GetMapping("/overdue")
    public List<TaskResponseDto> getOverdueTasks() {
        if (SecurityUtils.isAdmin()) {
            return taskService.getOverdueTasks();
        }
        if (SecurityUtils.isLead()) {
            return taskService.getOverdueTasksByProjectOwner(SecurityUtils.currentUserId());
        }
        if (SecurityUtils.isDeveloper()) {
            return taskService.getOverdueTasksByAssignedUser(SecurityUtils.currentUserId());
        }
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN);
    }

    /**
     * GET /api/tasks/project/{projectId}/status/{status}
     * Applies the same project-level visibility check as GET /project/{projectId}.
     */
    @GetMapping("/project/{projectId}/status/{status}")
    public List<TaskResponseDto> getTasksByProjectAndStatus(
            @PathVariable Long projectId,
            @PathVariable String status) {
        authz.assertCanReadProject(projectId);
        if (SecurityUtils.isDeveloper()) {
            return taskService.getTasksByProjectStatusAndAssignedUser(
                    projectId, status, SecurityUtils.currentUserId());
        }
        return taskService.getTasksByProjectAndStatus(projectId, status);
    }
}
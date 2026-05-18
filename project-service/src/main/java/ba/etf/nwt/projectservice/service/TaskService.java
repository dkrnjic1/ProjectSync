package ba.etf.nwt.projectservice.service;

import ba.etf.nwt.projectservice.dto.TaskCreateDto;
import ba.etf.nwt.projectservice.dto.TaskResponseDto;
import ba.etf.nwt.projectservice.dto.TaskStatusUpdateDto;
import ba.etf.nwt.projectservice.dto.TaskUpdateDto;
import ba.etf.nwt.projectservice.dto.event.TaskAssignedEvent;
import ba.etf.nwt.projectservice.entity.Project;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.exception.InvalidStatusException;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.repository.ProjectRepository;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import ba.etf.nwt.projectservice.service.messaging.TaskEventProducer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository      taskRepository;
    private final ProjectRepository   projectRepository;
    private final UserCacheService    userCacheService;
    private final TaskEventProducer taskEventProducer;

    // ═══════════════════════════════════════════════════════════════════════════
    // Existing methods — preserved exactly, no logic changes
    // ═══════════════════════════════════════════════════════════════════════════

    public Page<TaskResponseDto> getAllTasks(Pageable pageable) {
        return taskRepository.findAll(pageable)
                .map(this::mapToResponse);
    }

    public TaskResponseDto getTaskById(Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " + id + " not found"));
        return mapToResponse(task);
    }

    public List<TaskResponseDto> getTasksByProjectId(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project with id " + projectId + " not found");
        }
        return taskRepository.findByProjectId(projectId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public TaskResponseDto createTask(TaskCreateDto dto) {
        if (!projectRepository.existsById(dto.getProjectId())) {
            throw new ResourceNotFoundException("Project with id " + dto.getProjectId() + " not found");
        }

        userCacheService.getOrFetchUser(dto.getAssignedUserId());

        Task task = new Task();
        task.setTitle(dto.getTitle());
        task.setProjectId(dto.getProjectId());
        task.setAssignedUserId(dto.getAssignedUserId());
        task.setDeadline(dto.getDeadline());
        task.setDescription(dto.getDescription());
        task.setPriority(dto.getPriority());
        task.setStatus(dto.getStatus() == null ? "ASSIGNMENT_PENDING" : dto.getStatus().toUpperCase());

        log.info("START task creation");

        Task saved = taskRepository.save(task);

        log.info("TASK SAVED");
        try {

            log.info("BEFORE publish");

            taskEventProducer.publishTaskAssigned(
                    new TaskAssignedEvent(
                            saved.getTaskId(),
                            saved.getProjectId(),
                            saved.getAssignedUserId(),
                            saved.getTitle(),
                            0
                    )
            );

            log.info("AFTER publish");

        } catch(Exception ex) {

            log.error("PUBLISH FAILED", ex);
        }

        log.info("EVENT PUBLISHED");

        recalculateProjectProgress(dto.getProjectId());

        return mapToResponse(saved);
    }

    public List<TaskResponseDto> createTasksBatch(List<TaskCreateDto> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            throw new IllegalArgumentException("Task list cannot be empty");
        }

        Set<Long> affectedProjects = new HashSet<>();

        List<Task> tasks = dtos.stream().map(dto -> {
            if (!projectRepository.existsById(dto.getProjectId())) {
                throw new ResourceNotFoundException("Project with id " + dto.getProjectId() + " not found");
            }

            userCacheService.getOrFetchUser(dto.getAssignedUserId());

            Task task = new Task();
            task.setTitle(dto.getTitle());
            task.setProjectId(dto.getProjectId());
            task.setAssignedUserId(dto.getAssignedUserId());
            task.setDeadline(dto.getDeadline());
            task.setDescription(dto.getDescription());
            task.setPriority(dto.getPriority());
            task.setStatus(dto.getStatus() == null ? "ASSIGNMENT_PENDING" : dto.getStatus().toUpperCase());

            affectedProjects.add(dto.getProjectId());
            return task;
        }).toList();

        List<Task> savedTasks = taskRepository.saveAll(tasks);

        for (Long projectId : affectedProjects) {
            recalculateProjectProgress(projectId);
        }

        return savedTasks.stream()
                .map(this::mapToResponse)
                .toList();
    }

    public TaskResponseDto updateTask(Long id, TaskUpdateDto dto) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " + id + " not found"));

        if (dto.getTitle() != null)       task.setTitle(dto.getTitle());

        if (dto.getAssignedUserId() != null) {
            userCacheService.getOrFetchUser(dto.getAssignedUserId());
            task.setAssignedUserId(dto.getAssignedUserId());
        }

        if (dto.getDeadline() != null)    task.setDeadline(dto.getDeadline());
        if (dto.getDescription() != null) task.setDescription(dto.getDescription());
        if (dto.getPriority() != null)    task.setPriority(dto.getPriority());
        if (dto.getStatus() != null)      task.setStatus(dto.getStatus().toUpperCase());

        Task updated = taskRepository.save(task);
        recalculateProjectProgress(task.getProjectId());

        return mapToResponse(updated);
    }

    public TaskResponseDto updateTaskStatus(Long id, TaskStatusUpdateDto dto) {
        if (dto.getStatus() == null) {
            throw new InvalidStatusException("Status cannot be null");
        }

        Set<String> allowedStatuses = Set.of("TODO", "IN_PROGRESS", "DONE", "BLOCKED");
        String newStatus = dto.getStatus().toUpperCase();

        if (!allowedStatuses.contains(newStatus)) {
            throw new InvalidStatusException("Invalid status: " + dto.getStatus() +
                    ". Allowed values: TODO, IN_PROGRESS, DONE, BLOCKED");
        }

        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " + id + " not found"));

        task.setStatus(newStatus);
        Task updated = taskRepository.save(task);

        try {
            recalculateProjectProgress(task.getProjectId());
        } catch (Exception e) {
            System.err.println("Failed to recalculate project progress: " + e.getMessage());
        }

        return mapToResponse(updated);
    }

    public void deleteTask(Long id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " + id + " not found"));

        Long projectId = task.getProjectId();
        taskRepository.deleteById(id);
        recalculateProjectProgress(projectId);
    }

    public List<TaskResponseDto> getOverdueTasks() {
        return taskRepository.findOverdueTasks()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<TaskResponseDto> getCompletedTasks() {
        return taskRepository.findAllCompletedTasks()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<TaskResponseDto> getTasksByProjectAndStatus(Long projectId, String status) {
        return taskRepository.findByProjectIdAndStatus(projectId, status.toUpperCase())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // New methods — required by the scoped controller logic
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * GET / for LEAD — paginated tasks across all projects they own.
     */
    public Page<TaskResponseDto> getTasksByProjectOwner(Long ownerUserId, Pageable pageable) {
        return taskRepository.findByProjectOwnerUserId(ownerUserId, pageable)
                .map(this::mapToResponse);
    }

    /**
     * GET / for DEVELOPER — paginated tasks assigned to them.
     */
    public Page<TaskResponseDto> getTasksByAssignedUser(Long userId, Pageable pageable) {
        return taskRepository.findByAssignedUserId(userId, pageable)
                .map(this::mapToResponse);
    }

    /**
     * GET /project/{projectId} for DEVELOPER — only their assigned tasks within the project.
     */
    public List<TaskResponseDto> getTasksByProjectIdAndAssignedUser(Long projectId, Long userId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project with id " + projectId + " not found");
        }
        return taskRepository.findByProjectIdAndAssignedUserId(projectId, userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /completed for DEVELOPER.
     */
    public List<TaskResponseDto> getCompletedTasksByAssignedUser(Long userId) {
        return taskRepository.findCompletedByAssignedUser(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /completed for LEAD.
     */
    public List<TaskResponseDto> getCompletedTasksByProjectOwner(Long ownerUserId) {
        return taskRepository.findCompletedByProjectOwner(ownerUserId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /overdue for DEVELOPER.
     */
    public List<TaskResponseDto> getOverdueTasksByAssignedUser(Long userId) {
        return taskRepository.findOverdueByAssignedUser(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /overdue for LEAD.
     */
    public List<TaskResponseDto> getOverdueTasksByProjectOwner(Long ownerUserId) {
        return taskRepository.findOverdueByProjectOwner(ownerUserId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /project/{projectId}/status/{status} for DEVELOPER.
     */
    public List<TaskResponseDto> getTasksByProjectStatusAndAssignedUser(
            Long projectId, String status, Long userId) {
        return taskRepository.findByProjectIdAndStatusAndAssignedUserId(
                        projectId, status.toUpperCase(), userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // Private helpers
    // ═══════════════════════════════════════════════════════════════════════════

    private void recalculateProjectProgress(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Project with id " + projectId + " not found"));

        List<Task> tasks = taskRepository.findByProjectId(projectId);

        if (tasks.isEmpty()) {
            project.setProgressPercent(0.0);
        } else {
            long doneCount = tasks.stream()
                    .filter(t -> "DONE".equalsIgnoreCase(t.getStatus()))
                    .count();
            project.setProgressPercent(((double) doneCount / tasks.size()) * 100.0);
        }

        projectRepository.save(project);
    }

    private TaskResponseDto mapToResponse(Task task) {
        String fullName = userCacheService.getUserFullNameSafe(task.getAssignedUserId());
        return new TaskResponseDto(
                task.getTaskId(),
                task.getTitle(),
                task.getProjectId(),
                task.getAssignedUserId(),
                fullName,
                task.getDeadline(),
                task.getStatus(),
                task.getDescription(),
                task.getPriority()
        );
    }
}
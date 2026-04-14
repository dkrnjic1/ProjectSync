package ba.etf.nwt.projectservice.service;

import ba.etf.nwt.projectservice.dto.TaskCreateDto;
import ba.etf.nwt.projectservice.dto.TaskResponseDto;
import ba.etf.nwt.projectservice.dto.TaskStatusUpdateDto;
import ba.etf.nwt.projectservice.dto.TaskUpdateDto;
import ba.etf.nwt.projectservice.entity.Project;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.exception.InvalidStatusException;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.repository.ProjectRepository;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
@Transactional
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final UserCacheService userCacheService;

    public TaskService(TaskRepository taskRepository,
                       ProjectRepository projectRepository,
                       UserCacheService userCacheService) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.userCacheService = userCacheService;
    }

    public List<TaskResponseDto> getAllTasks() {
        return taskRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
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

        if (dto.getStatus() == null) {
            task.setStatus("TODO");
        } else {
            task.setStatus(dto.getStatus().toUpperCase());
        }

        Task saved = taskRepository.save(task);

        recalculateProjectProgress(dto.getProjectId());

        return mapToResponse(saved);
    }

    public TaskResponseDto updateTask(Long id, TaskUpdateDto dto) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " + id + " not found"));

        if (dto.getTitle() != null) task.setTitle(dto.getTitle());

        if (dto.getAssignedUserId() != null) {
            userCacheService.getOrFetchUser(dto.getAssignedUserId());
            task.setAssignedUserId(dto.getAssignedUserId());
        }

        if (dto.getDeadline() != null) task.setDeadline(dto.getDeadline());
        if (dto.getDescription() != null) task.setDescription(dto.getDescription());
        if (dto.getPriority() != null) task.setPriority(dto.getPriority());
        if (dto.getStatus() != null) task.setStatus(dto.getStatus().toUpperCase());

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

    private void recalculateProjectProgress(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project with id " + projectId + " not found"));

        List<Task> tasks = taskRepository.findByProjectId(projectId);

        if (tasks.isEmpty()) {
            project.setProgressPercent(0.0);
        } else {
            long doneCount = tasks.stream()
                    .filter(t -> "DONE".equalsIgnoreCase(t.getStatus()))
                    .count();

            double progress = ((double) doneCount / tasks.size()) * 100.0;
            project.setProgressPercent(progress);
        }

        projectRepository.save(project);
    }

    private TaskResponseDto mapToResponse(Task task) {

        String fullName;

        try {
            fullName = userCacheService.getUserFullName(task.getAssignedUserId());
        } catch (Exception e) {
            fullName = "Unknown User";
        }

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
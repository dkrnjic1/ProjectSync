package ba.etf.nwt.projectservice.service;

import ba.etf.nwt.projectservice.dto.TaskDependencyCreateDto;
import ba.etf.nwt.projectservice.dto.TaskDependencyResponseDto;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.entity.TaskDependency;
import ba.etf.nwt.projectservice.exception.DuplicateResourceException;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.repository.TaskDependencyRepository;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Transactional
public class TaskDependencyService {

    private final TaskDependencyRepository dependencyRepository;
    private final TaskRepository taskRepository;

    public TaskDependencyService(TaskDependencyRepository dependencyRepository,
                                 TaskRepository taskRepository) {
        this.dependencyRepository = dependencyRepository;
        this.taskRepository = taskRepository;
    }

    public TaskDependencyResponseDto createDependency(TaskDependencyCreateDto dto) {

        if (dto.getTaskId().equals(dto.getDependsOnTaskId())) {
            throw new DuplicateResourceException("Task cannot depend on itself");
        }

        Task task = taskRepository.findById(dto.getTaskId())
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " + dto.getTaskId() + " not found"));

        Task dependsOnTask = taskRepository.findById(dto.getDependsOnTaskId())
                .orElseThrow(() -> new ResourceNotFoundException("Depends-on task with id " + dto.getDependsOnTaskId() + " not found"));

        if (!task.getProjectId().equals(dependsOnTask.getProjectId())) {
            throw new DuplicateResourceException("Tasks must belong to the same project");
        }

        if (dependencyRepository.existsByTaskIdAndDependsOnTaskId(dto.getTaskId(), dto.getDependsOnTaskId())) {
            throw new DuplicateResourceException("Dependency already exists");
        }

        TaskDependency dependency = new TaskDependency();
        dependency.setTaskId(dto.getTaskId());
        dependency.setDependsOnTaskId(dto.getDependsOnTaskId());

        TaskDependency saved = dependencyRepository.save(dependency);

        return mapToResponse(saved);
    }

    public List<TaskDependencyResponseDto> getDependenciesForTask(Long taskId) {

        if (!taskRepository.existsById(taskId)) {
            throw new ResourceNotFoundException("Task with id " + taskId + " not found");
        }

        return dependencyRepository.findByTaskId(taskId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public void deleteDependency(Long dependencyId) {

        if (!dependencyRepository.existsById(dependencyId)) {
            throw new ResourceNotFoundException("Dependency with id " + dependencyId + " not found");
        }

        dependencyRepository.deleteById(dependencyId);
    }

    private TaskDependencyResponseDto mapToResponse(TaskDependency dep) {
        return new TaskDependencyResponseDto(
                dep.getDependencyId(),
                dep.getTaskId(),
                dep.getDependsOnTaskId()
        );
    }
}
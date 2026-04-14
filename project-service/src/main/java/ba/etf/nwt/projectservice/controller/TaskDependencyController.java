package ba.etf.nwt.projectservice.controller;

import ba.etf.nwt.projectservice.dto.TaskDependencyCreateDto;
import ba.etf.nwt.projectservice.dto.TaskDependencyResponseDto;
import ba.etf.nwt.projectservice.service.TaskDependencyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/task-dependencies")
public class TaskDependencyController {

    private final TaskDependencyService dependencyService;

    public TaskDependencyController(TaskDependencyService dependencyService) {
        this.dependencyService = dependencyService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDependencyResponseDto createDependency(@Valid @RequestBody TaskDependencyCreateDto dto) {
        return dependencyService.createDependency(dto);
    }

    @GetMapping("/task/{taskId}")
    public List<TaskDependencyResponseDto> getDependenciesForTask(@PathVariable Long taskId) {
        return dependencyService.getDependenciesForTask(taskId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDependency(@PathVariable Long id) {
        dependencyService.deleteDependency(id);
    }
}
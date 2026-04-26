package ba.etf.nwt.projectservice.service;

import ba.etf.nwt.projectservice.dto.TaskDependencyCreateDto;
import ba.etf.nwt.projectservice.dto.TaskDependencyResponseDto;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.entity.TaskDependency;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.repository.TaskDependencyRepository;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskDependencyServiceTest {

    @Mock
    private TaskDependencyRepository dependencyRepository;

    @Mock
    private TaskRepository taskRepository;

    @InjectMocks
    private TaskDependencyService dependencyService;

    private Task taskA;
    private Task taskB;
    private TaskDependency dependency;
    private TaskDependencyResponseDto dependencyResponseDto;

    @BeforeEach
    void setUp() {
        taskA = new Task();
        taskA.setTitle("Task A");
        taskA.setProjectId(1L);
        taskA.setAssignedUserId(3L);
        taskA.setStatus("TODO");

        taskB = new Task();
        taskB.setTitle("Task B");
        taskB.setProjectId(1L);
        taskB.setAssignedUserId(3L);
        taskB.setStatus("TODO");

        dependency = new TaskDependency();
        dependency.setDependencyId(1L);
        dependency.setTaskId(1L);
        dependency.setDependsOnTaskId(2L);

        dependencyResponseDto = new TaskDependencyResponseDto();
        dependencyResponseDto.setDependencyId(1L);
        dependencyResponseDto.setTaskId(1L);
        dependencyResponseDto.setDependsOnTaskId(2L);
    }

    private TaskDependencyResponseDto mapToResponse(TaskDependency dep) {
        TaskDependencyResponseDto dto = new TaskDependencyResponseDto();
        dto.setDependencyId(dep.getDependencyId());
        dto.setTaskId(dep.getTaskId());
        dto.setDependsOnTaskId(dep.getDependsOnTaskId());
        return dto;
    }

    // ------------------------------------------------------------------ CREATE

    @Test
    void createDependency_ShouldReturnDTO_WhenValid() {
        TaskDependencyCreateDto dto = new TaskDependencyCreateDto();
        dto.setTaskId(1L);
        dto.setDependsOnTaskId(2L);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(taskA));
        when(taskRepository.findById(2L)).thenReturn(Optional.of(taskB));
        when(dependencyRepository.existsByTaskIdAndDependsOnTaskId(1L, 2L)).thenReturn(false);
        when(dependencyRepository.save(any(TaskDependency.class))).thenReturn(dependency);

        TaskDependencyResponseDto result = dependencyService.createDependency(dto);

        assertThat(result).isNotNull();
        assertThat(result.getTaskId()).isEqualTo(1L);
        assertThat(result.getDependsOnTaskId()).isEqualTo(2L);
        verify(dependencyRepository).save(any(TaskDependency.class));
    }

    @Test
    void createDependency_ShouldThrowBadRequest_WhenTaskDependsOnItself() {
        TaskDependencyCreateDto dto = new TaskDependencyCreateDto();
        dto.setTaskId(1L);
        dto.setDependsOnTaskId(1L);

        assertThatThrownBy(() -> dependencyService.createDependency(dto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("itself");

        verify(taskRepository, never()).findById(any());
        verify(dependencyRepository, never()).save(any());
    }

    @Test
    void createDependency_ShouldThrow_WhenTaskNotFound() {
        TaskDependencyCreateDto dto = new TaskDependencyCreateDto();
        dto.setTaskId(99L);
        dto.setDependsOnTaskId(2L);

        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dependencyService.createDependency(dto))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(dependencyRepository, never()).save(any());
    }

    @Test
    void createDependency_ShouldThrow_WhenDependsOnTaskNotFound() {
        TaskDependencyCreateDto dto = new TaskDependencyCreateDto();
        dto.setTaskId(1L);
        dto.setDependsOnTaskId(99L);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(taskA));
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dependencyService.createDependency(dto))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void createDependency_ShouldThrowBadRequest_WhenTasksInDifferentProjects() {
        taskB.setProjectId(99L);

        TaskDependencyCreateDto dto = new TaskDependencyCreateDto();
        dto.setTaskId(1L);
        dto.setDependsOnTaskId(2L);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(taskA));
        when(taskRepository.findById(2L)).thenReturn(Optional.of(taskB));

        assertThatThrownBy(() -> dependencyService.createDependency(dto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("same project");

        verify(dependencyRepository, never()).save(any());
    }

    @Test
    void createDependency_ShouldThrowBadRequest_WhenDependencyAlreadyExists() {
        TaskDependencyCreateDto dto = new TaskDependencyCreateDto();
        dto.setTaskId(1L);
        dto.setDependsOnTaskId(2L);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(taskA));
        when(taskRepository.findById(2L)).thenReturn(Optional.of(taskB));
        when(dependencyRepository.existsByTaskIdAndDependsOnTaskId(1L, 2L)).thenReturn(true);

        assertThatThrownBy(() -> dependencyService.createDependency(dto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("already exists");

        verify(dependencyRepository, never()).save(any());
    }

    // ------------------------------------------------------------------ GET DEPENDENCIES FOR TASK

    @Test
    void getDependenciesForTask_ShouldReturnList_WhenTaskExists() {
        when(taskRepository.existsById(1L)).thenReturn(true);
        when(dependencyRepository.findByTaskId(1L)).thenReturn(List.of(dependency));

        List<TaskDependencyResponseDto> result = dependencyService.getDependenciesForTask(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTaskId()).isEqualTo(1L);
    }

    @Test
    void getDependenciesForTask_ShouldReturnEmptyList_WhenNoDependencies() {
        when(taskRepository.existsById(1L)).thenReturn(true);
        when(dependencyRepository.findByTaskId(1L)).thenReturn(List.of());

        List<TaskDependencyResponseDto> result = dependencyService.getDependenciesForTask(1L);

        assertThat(result).isEmpty();
    }

    @Test
    void getDependenciesForTask_ShouldThrow_WhenTaskNotFound() {
        when(taskRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> dependencyService.getDependenciesForTask(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ------------------------------------------------------------------ DELETE

    @Test
    void deleteDependency_ShouldCallDelete_WhenExists() {
        when(dependencyRepository.existsById(1L)).thenReturn(true);

        dependencyService.deleteDependency(1L);

        verify(dependencyRepository).deleteById(1L);
    }

    @Test
    void deleteDependency_ShouldThrow_WhenNotFound() {
        when(dependencyRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> dependencyService.deleteDependency(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(dependencyRepository, never()).deleteById(any());
    }
}
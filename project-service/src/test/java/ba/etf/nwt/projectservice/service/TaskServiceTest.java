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
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private TaskService taskService;

    private Project project;
    private Task task;

    @BeforeEach
    void setUp() {
        project = new Project();
        project.setName("Test Project");
        project.setStatus("ACTIVE");
        project.setProgressPercent(0.0);

        task = new Task();
        task.setTitle("Implement login");
        task.setProjectId(1L);
        task.setAssignedUserId(3L);
        task.setStatus("TODO");
        task.setPriority("HIGH");
    }

    private TaskResponseDto mapToResponse(Task task) {
        TaskResponseDto dto = new TaskResponseDto();
        dto.setTaskId(task.getTaskId());
        dto.setTitle(task.getTitle());
        dto.setProjectId(task.getProjectId());
        dto.setAssignedUserId(task.getAssignedUserId());
        dto.setStatus(task.getStatus());
        dto.setPriority(task.getPriority());
        return dto;
    }

    // ------------------------------------------------------------------ CREATE

    @Test
    void createTask_ShouldReturnDTO_WhenProjectExists() {
        TaskCreateDto dto = new TaskCreateDto();
        dto.setTitle("Implement login");
        dto.setProjectId(1L);
        dto.setAssignedUserId(3L);
        dto.setPriority("HIGH");

        // Mock za existsById (prva provjera u createTask)
        when(projectRepository.existsById(1L)).thenReturn(true);

        // ⚠️ BITNO: Koristi anyLong() umjesto 1L jer ne znamo koji će ID biti
        when(projectRepository.findById(anyLong())).thenReturn(Optional.of(project));

        Task savedTask = new Task();
        savedTask.setTitle("Implement login");
        savedTask.setProjectId(1L);
        savedTask.setAssignedUserId(3L);
        savedTask.setStatus("TODO");
        savedTask.setPriority("HIGH");

        when(taskRepository.save(any(Task.class))).thenReturn(savedTask);
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(savedTask));

        TaskResponseDto result = taskService.createTask(dto);

        assertThat(result).isNotNull();
        assertThat(result.getTitle()).isEqualTo("Implement login");
        verify(taskRepository).save(any(Task.class));
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void createTask_ShouldSetStatusToTODO_WhenStatusNotProvided() {
        TaskCreateDto dto = new TaskCreateDto();
        dto.setTitle("Implement logout");
        dto.setProjectId(1L);
        dto.setAssignedUserId(3L);

        when(projectRepository.existsById(1L)).thenReturn(true);
        when(projectRepository.findById(anyLong())).thenReturn(Optional.of(project));

        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task saved = inv.getArgument(0);
            assertThat(saved.getStatus()).isEqualTo("TODO");
            return saved;
        });
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task));

        taskService.createTask(dto);

        verify(taskRepository).save(any(Task.class));
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void createTask_ShouldUseProvidedStatus_WhenStatusGiven() {
        TaskCreateDto dto = new TaskCreateDto();
        dto.setTitle("Fix bug");
        dto.setProjectId(1L);
        dto.setAssignedUserId(3L);
        dto.setStatus("IN_PROGRESS");

        when(projectRepository.existsById(1L)).thenReturn(true);
        when(projectRepository.findById(anyLong())).thenReturn(Optional.of(project));

        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task saved = inv.getArgument(0);
            assertThat(saved.getStatus()).isEqualTo("IN_PROGRESS");
            return saved;
        });
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task));

        taskService.createTask(dto);

        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void createTask_ShouldThrow_WhenProjectNotFound() {
        TaskCreateDto dto = new TaskCreateDto();
        dto.setTitle("Task");
        dto.setProjectId(99L);
        dto.setAssignedUserId(3L);

        // existsById vraća false - neće doći do findById
        when(projectRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> taskService.createTask(dto))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(taskRepository, never()).save(any());
    }

    // ------------------------------------------------------------------ GET BY ID

    @Test
    void getTaskById_ShouldReturnDTO_WhenFound() {
        Task existingTask = new Task();
        existingTask.setTitle("Implement login");
        existingTask.setProjectId(1L);
        existingTask.setAssignedUserId(3L);
        existingTask.setStatus("TODO");
        existingTask.setPriority("HIGH");

        when(taskRepository.findById(1L)).thenReturn(Optional.of(existingTask));

        TaskResponseDto result = taskService.getTaskById(1L);

        assertThat(result).isNotNull();
        assertThat(result.getTitle()).isEqualTo("Implement login");
    }

    @Test
    void getTaskById_ShouldThrow_WhenNotFound() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.getTaskById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ------------------------------------------------------------------ GET ALL

    @Test
    void getAllTasks_ShouldReturnList() {
        Task task1 = new Task();
        task1.setTitle("Task 1");
        task1.setProjectId(1L);

        Task task2 = new Task();
        task2.setTitle("Task 2");
        task2.setProjectId(1L);

        when(taskRepository.findAll()).thenReturn(List.of(task1, task2));

        List<TaskResponseDto> result = taskService.getAllTasks();

        assertThat(result).hasSize(2);
    }

    @Test
    void getAllTasks_ShouldReturnEmptyList_WhenNone() {
        when(taskRepository.findAll()).thenReturn(List.of());

        List<TaskResponseDto> result = taskService.getAllTasks();

        assertThat(result).isEmpty();
    }

    // ------------------------------------------------------------------ GET BY PROJECT

    @Test
    void getTasksByProjectId_ShouldReturnFilteredList() {
        Task task1 = new Task();
        task1.setTitle("Task 1");
        task1.setProjectId(1L);

        when(projectRepository.existsById(1L)).thenReturn(true);
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task1));

        List<TaskResponseDto> result = taskService.getTasksByProjectId(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProjectId()).isEqualTo(1L);
    }

    @Test
    void getTasksByProjectId_ShouldThrow_WhenProjectNotFound() {
        when(projectRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> taskService.getTasksByProjectId(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ------------------------------------------------------------------ UPDATE

    @Test
    void updateTask_ShouldUpdateFields_WhenProvided() {
        TaskUpdateDto dto = new TaskUpdateDto();
        dto.setTitle("Updated title");
        dto.setPriority("LOW");

        Task existingTask = new Task();
        existingTask.setTitle("Original title");
        existingTask.setPriority("HIGH");
        existingTask.setProjectId(1L);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(existingTask));
        when(taskRepository.save(any())).thenReturn(existingTask);
        // updateTask također poziva recalculateProjectProgress, pa treba i ovo:
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(existingTask));

        TaskResponseDto result = taskService.updateTask(1L, dto);

        assertThat(result).isNotNull();
        verify(taskRepository).save(argThat(t ->
                t.getTitle().equals("Updated title") &&
                        t.getPriority().equals("LOW")
        ));
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void updateTask_ShouldNotOverwriteFields_WhenDTOFieldsAreNull() {
        TaskUpdateDto dto = new TaskUpdateDto();

        Task existingTask = new Task();
        existingTask.setTitle("Original title");
        existingTask.setPriority("HIGH");
        existingTask.setProjectId(1L);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(existingTask));
        when(taskRepository.save(any())).thenReturn(existingTask);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(existingTask));

        taskService.updateTask(1L, dto);

        verify(taskRepository).save(argThat(t ->
                t.getTitle().equals("Original title") &&
                        t.getPriority().equals("HIGH")
        ));
    }

    @Test
    void updateTask_ShouldThrow_WhenNotFound() {
        TaskUpdateDto dto = new TaskUpdateDto();
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.updateTask(99L, dto))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ------------------------------------------------------------------ UPDATE STATUS

    @Test
    void updateTaskStatus_ShouldSetDone_WhenValidStatus() {
        TaskStatusUpdateDto dto = new TaskStatusUpdateDto();
        dto.setStatus("DONE");

        Task existingTask = new Task();
        existingTask.setStatus("TODO");
        existingTask.setProjectId(1L);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(existingTask));
        when(taskRepository.save(any())).thenReturn(existingTask);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(existingTask));

        taskService.updateTaskStatus(1L, dto);

        verify(taskRepository).save(argThat(t -> t.getStatus().equals("DONE")));
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void updateTaskStatus_ShouldAcceptLowercase_AndNormalize() {
        TaskStatusUpdateDto dto = new TaskStatusUpdateDto();
        dto.setStatus("in_progress");

        Task existingTask = new Task();
        existingTask.setStatus("TODO");
        existingTask.setProjectId(1L);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(existingTask));
        when(taskRepository.save(any())).thenReturn(existingTask);
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(existingTask));

        taskService.updateTaskStatus(1L, dto);

        verify(taskRepository).save(argThat(t -> t.getStatus().equals("IN_PROGRESS")));
    }

    @Test
    void updateTaskStatus_ShouldThrow_WhenInvalidStatus() {
        TaskStatusUpdateDto dto = new TaskStatusUpdateDto();
        dto.setStatus("INVALID_STATUS");

        assertThatThrownBy(() -> taskService.updateTaskStatus(1L, dto))
                .isInstanceOf(InvalidStatusException.class)
                .hasMessageContaining("Invalid status: INVALID_STATUS");

        verify(taskRepository, never()).save(any());
        verify(projectRepository, never()).save(any());
    }

    @Test
    void updateTaskStatus_ShouldThrow_WhenTaskNotFound() {
        TaskStatusUpdateDto dto = new TaskStatusUpdateDto();
        dto.setStatus("DONE");

        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.updateTaskStatus(99L, dto))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ------------------------------------------------------------------ DELETE

    @Test
    void deleteTask_ShouldDeleteAndRecalculateProgress() {
        Task existingTask = new Task();
        existingTask.setProjectId(1L);

        when(taskRepository.findById(1L)).thenReturn(Optional.of(existingTask));
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of());

        taskService.deleteTask(1L);

        verify(taskRepository).deleteById(1L);
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void deleteTask_ShouldThrow_WhenNotFound() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.deleteTask(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(taskRepository, never()).deleteById(any());
    }
}
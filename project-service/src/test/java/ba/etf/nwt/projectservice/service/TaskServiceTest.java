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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserCacheService userCacheService;

    @InjectMocks
    private TaskService taskService;

    private Project project;
    private Task task;

    @BeforeEach
    void setUp() {
        project = new Project();
        project.setProjectId(1L);
        project.setName("Test Project");
        project.setStatus("ACTIVE");
        project.setProgressPercent(0.0);

        task = new Task();
        task.setTaskId(1L);
        task.setTitle("Implement login");
        task.setProjectId(1L);
        task.setAssignedUserId(3L);
        task.setStatus("TODO");
        task.setPriority("HIGH");
        task.setDeadline(new Date());
    }

    // ------------------------------------------------------------------ CREATE

    @Test
    void createTask_ShouldReturnDTO_WhenProjectExists() {
        TaskCreateDto dto = new TaskCreateDto();
        dto.setTitle("Implement login");
        dto.setProjectId(1L);
        dto.setAssignedUserId(3L);
        dto.setPriority("HIGH");

        when(projectRepository.existsById(1L)).thenReturn(true);
        when(projectRepository.findById(anyLong())).thenReturn(Optional.of(project));
        when(taskRepository.save(any(Task.class))).thenReturn(task);
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task));

        TaskResponseDto result = taskService.createTask(dto);

        assertThat(result).isNotNull();
        assertThat(result.getTitle()).isEqualTo("Implement login");

        verify(userCacheService).getOrFetchUser(3L);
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
            return task;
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
            return task;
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

        when(projectRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> taskService.createTask(dto))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(taskRepository, never()).save(any());
    }

    // ------------------------------------------------------------------ BATCH

    @Test
    void createTasksBatch_ShouldSaveAllTasksAndRecalculateProgress() {
        TaskCreateDto dto1 = new TaskCreateDto();
        dto1.setTitle("Task 1");
        dto1.setProjectId(1L);
        dto1.setAssignedUserId(2L);

        TaskCreateDto dto2 = new TaskCreateDto();
        dto2.setTitle("Task 2");
        dto2.setProjectId(1L);
        dto2.setAssignedUserId(3L);

        Task t1 = new Task();
        t1.setTaskId(1L);
        t1.setProjectId(1L);
        t1.setStatus("TODO");

        Task t2 = new Task();
        t2.setTaskId(2L);
        t2.setProjectId(1L);
        t2.setStatus("TODO");

        when(projectRepository.existsById(1L)).thenReturn(true);
        when(taskRepository.saveAll(any())).thenReturn(List.of(t1, t2));

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(t1, t2));

        List<TaskResponseDto> result = taskService.createTasksBatch(List.of(dto1, dto2));

        assertThat(result).hasSize(2);

        verify(taskRepository).saveAll(any());
        verify(projectRepository).save(any(Project.class));
        verify(userCacheService).getOrFetchUser(2L);
        verify(userCacheService).getOrFetchUser(3L);
    }

    @Test
    void createTasksBatch_ShouldThrow_WhenEmptyList() {
        assertThatThrownBy(() -> taskService.createTasksBatch(List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");
    }

    // ------------------------------------------------------------------ GET BY ID

    @Test
    void getTaskById_ShouldReturnDTO_WhenFound() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));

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

    // ------------------------------------------------------------------ GET ALL (PAGED)

    @Test
    void getAllTasks_ShouldReturnPage() {
        Page<Task> page = new PageImpl<>(
                List.of(task),
                PageRequest.of(0, 10),
                1
        );

        when(taskRepository.findAll(any(PageRequest.class))).thenReturn(page);

        Page<TaskResponseDto> result = taskService.getAllTasks(PageRequest.of(0, 10));

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("Implement login");
    }

    // ------------------------------------------------------------------ OVERDUE

    @Test
    void getOverdueTasks_ShouldReturnList() {
        when(taskRepository.findOverdueTasks()).thenReturn(List.of(task));

        List<TaskResponseDto> result = taskService.getOverdueTasks();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("Implement login");
    }

    // ------------------------------------------------------------------ GET BY PROJECT

    @Test
    void getTasksByProjectId_ShouldReturnFilteredList() {
        when(projectRepository.existsById(1L)).thenReturn(true);
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task));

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

        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any())).thenReturn(task);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task));

        TaskResponseDto result = taskService.updateTask(1L, dto);

        assertThat(result).isNotNull();

        verify(taskRepository).save(argThat(t ->
                t.getTitle().equals("Updated title") &&
                        t.getPriority().equals("LOW")
        ));

        verify(projectRepository).save(any(Project.class));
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

        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any())).thenReturn(task);

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task));

        taskService.updateTaskStatus(1L, dto);

        verify(taskRepository).save(argThat(t -> t.getStatus().equals("DONE")));
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void updateTaskStatus_ShouldThrow_WhenInvalidStatus() {
        TaskStatusUpdateDto dto = new TaskStatusUpdateDto();
        dto.setStatus("INVALID_STATUS");

        assertThatThrownBy(() -> taskService.updateTaskStatus(1L, dto))
                .isInstanceOf(InvalidStatusException.class);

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
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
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
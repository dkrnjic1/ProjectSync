package ba.etf.nwt.projectservice.controller;

import ba.etf.nwt.projectservice.dto.TaskCreateDto;
import ba.etf.nwt.projectservice.dto.TaskResponseDto;
import ba.etf.nwt.projectservice.dto.TaskStatusUpdateDto;
import ba.etf.nwt.projectservice.exception.GlobalExceptionHandler;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.security.ProjectAuthorizationService;
import ba.etf.nwt.projectservice.service.TaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;  // <-- DODATI
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TaskControllerTest {

    private final TaskService taskService = mock(TaskService.class);
    private final ProjectAuthorizationService projectAuthorizationService = mock(ProjectAuthorizationService.class);


    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new TaskController(taskService, projectAuthorizationService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())  // <-- DODATI
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void getAllTasks_shouldReturnTasksPaged() throws Exception {
        TaskResponseDto task1 = new TaskResponseDto();
        task1.setTaskId(1L);
        task1.setTitle("Task 1");
        task1.setStatus("TODO");

        TaskResponseDto task2 = new TaskResponseDto();
        task2.setTaskId(2L);
        task2.setTitle("Task 2");
        task2.setStatus("IN_PROGRESS");

        Page<TaskResponseDto> page = new PageImpl<>(
                List.of(task1, task2),
                PageRequest.of(0, 10),
                2
        );

        when(taskService.getAllTasks(any())).thenReturn(page);

        mockMvc.perform(get("/api/tasks?page=0&size=10&sort=title,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Task 1"))
                .andExpect(jsonPath("$.content[1].title").value("Task 2"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.number").value(0));
    }

    @Test
    void getTaskById_shouldReturnTask_whenExists() throws Exception {
        TaskResponseDto task = new TaskResponseDto();
        task.setTaskId(1L);
        task.setTitle("Test Task");
        task.setStatus("TODO");

        when(taskService.getTaskById(1L)).thenReturn(task);

        mockMvc.perform(get("/api/tasks/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Test Task"))
                .andExpect(jsonPath("$.status").value("TODO"));
    }

    @Test
    void getTaskById_shouldReturn404_whenNotFound() throws Exception {
        when(taskService.getTaskById(99L))
                .thenThrow(new ResourceNotFoundException("Task not found with id: 99"));

        mockMvc.perform(get("/api/tasks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void getTasksByProjectId_shouldReturnTasks() throws Exception {
        TaskResponseDto task = new TaskResponseDto();
        task.setTaskId(1L);
        task.setTitle("Project Task");
        task.setProjectId(1L);

        when(taskService.getTasksByProjectId(1L)).thenReturn(List.of(task));

        mockMvc.perform(get("/api/tasks/project/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].projectId").value(1));
    }

    @Test
    void getTasksByProjectId_shouldReturn404_whenProjectNotFound() throws Exception {
        when(taskService.getTasksByProjectId(99L))
                .thenThrow(new ResourceNotFoundException("Project not found with id: 99"));

        mockMvc.perform(get("/api/tasks/project/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void getOverdueTasks_shouldReturnList() throws Exception {
        TaskResponseDto task = new TaskResponseDto();
        task.setTaskId(5L);
        task.setTitle("Overdue task");
        task.setStatus("TODO");

        when(taskService.getOverdueTasks()).thenReturn(List.of(task));

        mockMvc.perform(get("/api/tasks/overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Overdue task"));
    }

    @Test
    void createTask_shouldReturnCreated_whenValid() throws Exception {
        TaskCreateDto dto = new TaskCreateDto();
        dto.setTitle("New Task");
        dto.setProjectId(1L);
        dto.setAssignedUserId(3L);

        TaskResponseDto response = new TaskResponseDto();
        response.setTaskId(1L);
        response.setTitle("New Task");
        response.setStatus("TODO");

        when(taskService.createTask(any(TaskCreateDto.class))).thenReturn(response);

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("New Task"))
                .andExpect(jsonPath("$.status").value("TODO"));
    }

    @Test
    void createTasksBatch_shouldReturnCreated_whenValid() throws Exception {
        TaskCreateDto dto1 = new TaskCreateDto();
        dto1.setTitle("Task 1");
        dto1.setProjectId(1L);
        dto1.setAssignedUserId(2L);

        TaskCreateDto dto2 = new TaskCreateDto();
        dto2.setTitle("Task 2");
        dto2.setProjectId(1L);
        dto2.setAssignedUserId(3L);

        TaskResponseDto resp1 = new TaskResponseDto();
        resp1.setTaskId(1L);
        resp1.setTitle("Task 1");

        TaskResponseDto resp2 = new TaskResponseDto();
        resp2.setTaskId(2L);
        resp2.setTitle("Task 2");

        when(taskService.createTasksBatch(any())).thenReturn(List.of(resp1, resp2));

        mockMvc.perform(post("/api/tasks/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(List.of(dto1, dto2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].title").value("Task 1"))
                .andExpect(jsonPath("$[1].title").value("Task 2"));
    }

    @Test
    void createTask_shouldReturn400_whenTitleMissing() throws Exception {
        String invalidJson = """
                {
                    "projectId": 1,
                    "assignedUserId": 3
                }
                """;

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"));
    }

    @Test
    void createTask_shouldReturn400_whenProjectIdMissing() throws Exception {
        String invalidJson = """
                {
                    "title": "Some Task",
                    "assignedUserId": 3
                }
                """;

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"));
    }

    @Test
    void updateTask_shouldReturn200_whenValid() throws Exception {
        String updateJson = """
                {
                    "title": "Updated Task",
                    "priority": "HIGH"
                }
                """;

        TaskResponseDto response = new TaskResponseDto();
        response.setTaskId(1L);
        response.setTitle("Updated Task");
        response.setPriority("HIGH");

        when(taskService.updateTask(eq(1L), any())).thenReturn(response);

        mockMvc.perform(put("/api/tasks/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Task"))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void updateTask_shouldReturn404_whenNotFound() throws Exception {
        String updateJson = """
                {
                    "title": "Updated Task"
                }
                """;

        when(taskService.updateTask(eq(99L), any()))
                .thenThrow(new ResourceNotFoundException("Task not found with id: 99"));

        mockMvc.perform(put("/api/tasks/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void updateTaskStatus_shouldReturn200_whenValid() throws Exception {
        TaskStatusUpdateDto dto = new TaskStatusUpdateDto();
        dto.setStatus("DONE");

        TaskResponseDto response = new TaskResponseDto();
        response.setTaskId(1L);
        response.setTitle("Task");
        response.setStatus("DONE");

        when(taskService.updateTaskStatus(eq(1L), any())).thenReturn(response);

        mockMvc.perform(patch("/api/tasks/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
    }

    @Test
    void updateTaskStatus_shouldReturn400_whenStatusBlank() throws Exception {
        String invalidJson = """
                {
                    "status": ""
                }
                """;

        mockMvc.perform(patch("/api/tasks/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"));
    }

    @Test
    void deleteTask_shouldReturn204_whenExists() throws Exception {
        doNothing().when(taskService).deleteTask(1L);

        mockMvc.perform(delete("/api/tasks/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteTask_shouldReturn404_whenNotFound() throws Exception {
        doThrow(new ResourceNotFoundException("Task not found with id: 99"))
                .when(taskService).deleteTask(99L);

        mockMvc.perform(delete("/api/tasks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }
}
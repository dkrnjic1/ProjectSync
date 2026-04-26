package ba.etf.nwt.projectservice.controller;

import ba.etf.nwt.projectservice.dto.TaskDependencyCreateDto;
import ba.etf.nwt.projectservice.dto.TaskDependencyResponseDto;
import ba.etf.nwt.projectservice.exception.GlobalExceptionHandler;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.service.TaskDependencyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TaskDependencyControllerTest {

    private final TaskDependencyService dependencyService = mock(TaskDependencyService.class);
    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new TaskDependencyController(dependencyService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void createDependency_shouldReturnCreated_whenValid() throws Exception {
        TaskDependencyCreateDto dto = new TaskDependencyCreateDto();
        dto.setTaskId(1L);
        dto.setDependsOnTaskId(2L);

        TaskDependencyResponseDto response = new TaskDependencyResponseDto();
        response.setDependencyId(1L);
        response.setTaskId(1L);
        response.setDependsOnTaskId(2L);

        when(dependencyService.createDependency(any(TaskDependencyCreateDto.class))).thenReturn(response);

        mockMvc.perform(post("/api/task-dependencies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskId").value(1))
                .andExpect(jsonPath("$.dependsOnTaskId").value(2));
    }

    @Test
    void createDependency_shouldReturn400_whenTaskIdMissing() throws Exception {
        String invalidJson = """
                {
                    "dependsOnTaskId": 2
                }
                """;

        mockMvc.perform(post("/api/task-dependencies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"));
    }

    @Test
    void createDependency_shouldReturn400_whenDependsOnTaskIdMissing() throws Exception {
        String invalidJson = """
                {
                    "taskId": 1
                }
                """;

        mockMvc.perform(post("/api/task-dependencies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"));
    }

    @Test
    void createDependency_shouldReturn404_whenTaskNotFound() throws Exception {
        TaskDependencyCreateDto dto = new TaskDependencyCreateDto();
        dto.setTaskId(99L);
        dto.setDependsOnTaskId(2L);

        when(dependencyService.createDependency(any(TaskDependencyCreateDto.class)))
                .thenThrow(new ResourceNotFoundException("Task not found with id: 99"));

        mockMvc.perform(post("/api/task-dependencies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void getDependenciesForTask_shouldReturnDependencies_whenTaskExists() throws Exception {
        TaskDependencyResponseDto dep1 = new TaskDependencyResponseDto();
        dep1.setDependencyId(1L);
        dep1.setTaskId(1L);
        dep1.setDependsOnTaskId(2L);

        TaskDependencyResponseDto dep2 = new TaskDependencyResponseDto();
        dep2.setDependencyId(2L);
        dep2.setTaskId(1L);
        dep2.setDependsOnTaskId(3L);

        when(dependencyService.getDependenciesForTask(1L)).thenReturn(List.of(dep1, dep2));

        mockMvc.perform(get("/api/task-dependencies/task/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].dependsOnTaskId").value(2))
                .andExpect(jsonPath("$[1].dependsOnTaskId").value(3));
    }

    @Test
    void getDependenciesForTask_shouldReturnEmptyList_whenNoDependencies() throws Exception {
        when(dependencyService.getDependenciesForTask(1L)).thenReturn(List.of());

        mockMvc.perform(get("/api/task-dependencies/task/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getDependenciesForTask_shouldReturn404_whenTaskNotFound() throws Exception {
        when(dependencyService.getDependenciesForTask(99L))
                .thenThrow(new ResourceNotFoundException("Task not found with id: 99"));

        mockMvc.perform(get("/api/task-dependencies/task/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void deleteDependency_shouldReturn204_whenExists() throws Exception {
        doNothing().when(dependencyService).deleteDependency(1L);

        mockMvc.perform(delete("/api/task-dependencies/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteDependency_shouldReturn404_whenNotFound() throws Exception {
        doThrow(new ResourceNotFoundException("Dependency not found with id: 99"))
                .when(dependencyService).deleteDependency(99L);

        mockMvc.perform(delete("/api/task-dependencies/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }
}
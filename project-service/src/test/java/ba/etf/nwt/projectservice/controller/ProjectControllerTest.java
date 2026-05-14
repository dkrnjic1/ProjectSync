package ba.etf.nwt.projectservice.controller;

import ba.etf.nwt.projectservice.dto.ProjectCreateDto;
import ba.etf.nwt.projectservice.dto.ProjectResponseDto;
import ba.etf.nwt.projectservice.exception.GlobalExceptionHandler;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.security.ProjectAuthorizationService;
import ba.etf.nwt.projectservice.service.ProjectService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Date;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProjectControllerTest {

    private final ProjectService projectService = mock(ProjectService.class);
    private final ProjectAuthorizationService projectAuthorizationService = mock(ProjectAuthorizationService.class);

    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new ProjectController(projectService, projectAuthorizationService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver()) // <-- FIX
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void getAllProjects_shouldReturnProjectsPaged() throws Exception {

        ProjectResponseDto project1 = new ProjectResponseDto();
        project1.setProjectId(1L);
        project1.setName("Project 1");
        project1.setStatus("ACTIVE");

        ProjectResponseDto project2 = new ProjectResponseDto();
        project2.setProjectId(2L);
        project2.setName("Project 2");
        project2.setStatus("ACTIVE");

        Page<ProjectResponseDto> page = new PageImpl<>(
                List.of(project1, project2),
                PageRequest.of(0, 10),
                2
        );

        when(projectService.getAllProjects(any())).thenReturn(page);

        mockMvc.perform(get("/api/projects?page=0&size=10&sort=name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Project 1"))
                .andExpect(jsonPath("$.content[1].name").value("Project 2"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.number").value(0));
    }

    @Test
    void getProjectById_shouldReturnProject_whenExists() throws Exception {
        ProjectResponseDto project = new ProjectResponseDto();
        project.setProjectId(1L);
        project.setName("Test Project");
        project.setStatus("ACTIVE");

        when(projectService.getProjectById(1L)).thenReturn(project);

        mockMvc.perform(get("/api/projects/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Test Project"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void getProjectById_shouldReturn404_whenNotFound() throws Exception {
        when(projectService.getProjectById(99L))
                .thenThrow(new ResourceNotFoundException("Project not found with id: 99"));

        mockMvc.perform(get("/api/projects/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void getProjectsByClientId_shouldReturnProjects() throws Exception {
        ProjectResponseDto project = new ProjectResponseDto();
        project.setProjectId(1L);
        project.setName("Client Project");
        project.setClientId(10L);

        when(projectService.getProjectsByClientId(10L)).thenReturn(List.of(project));

        mockMvc.perform(get("/api/projects/client/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].clientId").value(10));
    }

    @Test
    void getProjectsByOwnerUserId_shouldReturnProjects() throws Exception {
        ProjectResponseDto project = new ProjectResponseDto();
        project.setProjectId(1L);
        project.setName("Owner Project");
        project.setOwnerUserId(5L);

        when(projectService.getProjectsByOwnerUserId(5L)).thenReturn(List.of(project));

        mockMvc.perform(get("/api/projects/owner/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ownerUserId").value(5));
    }

    @Test
    void createProject_shouldReturnCreated_whenValid() throws Exception {
        ProjectCreateDto dto = new ProjectCreateDto();
        dto.setName("New Project");
        dto.setClientId(10L);
        dto.setOwnerUserId(5L);
        dto.setBudget(5000.0);
        dto.setDeadline(new Date());

        ProjectResponseDto response = new ProjectResponseDto();
        response.setProjectId(1L);
        response.setName("New Project");
        response.setStatus("ACTIVE");

        when(projectService.createProject(any(ProjectCreateDto.class))).thenReturn(response);

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("New Project"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void createProject_shouldReturn400_whenNameMissing() throws Exception {
        String invalidJson = """
                {
                    "clientId": 10,
                    "ownerUserId": 5,
                    "budget": 5000.0
                }
                """;

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"));
    }

    @Test
    void createProject_shouldReturn400_whenBudgetNegative() throws Exception {
        String invalidJson = """
                {
                    "name": "Bad Project",
                    "clientId": 10,
                    "ownerUserId": 5,
                    "budget": -100.0
                }
                """;

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"));
    }

    @Test
    void updateProject_shouldReturn200_whenValid() throws Exception {
        String updateJson = """
                {
                    "name": "Updated Project",
                    "budget": 9000.0
                }
                """;

        ProjectResponseDto response = new ProjectResponseDto();
        response.setProjectId(1L);
        response.setName("Updated Project");
        response.setBudget(9000.0);

        when(projectService.updateProject(eq(1L), any())).thenReturn(response);

        mockMvc.perform(put("/api/projects/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Project"))
                .andExpect(jsonPath("$.budget").value(9000.0));
    }

    @Test
    void updateProject_shouldReturn400_whenBudgetNegative() throws Exception {
        String invalidJson = """
                {
                    "budget": -50.0
                }
                """;

        mockMvc.perform(put("/api/projects/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"));
    }

    @Test
    void updateProject_shouldReturn404_whenNotFound() throws Exception {
        String updateJson = """
                {
                    "name": "Updated Project"
                }
                """;

        when(projectService.updateProject(eq(99L), any()))
                .thenThrow(new ResourceNotFoundException("Project not found with id: 99"));

        mockMvc.perform(put("/api/projects/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void deleteProject_shouldReturn204_whenExists() throws Exception {
        doNothing().when(projectService).deleteProject(1L);

        mockMvc.perform(delete("/api/projects/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteProject_shouldReturn404_whenNotFound() throws Exception {
        doThrow(new ResourceNotFoundException("Project not found with id: 99"))
                .when(projectService).deleteProject(99L);

        mockMvc.perform(delete("/api/projects/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }
}
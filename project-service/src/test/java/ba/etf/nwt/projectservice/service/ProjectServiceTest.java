package ba.etf.nwt.projectservice.service;

import ba.etf.nwt.projectservice.dto.ProjectCreateDto;
import ba.etf.nwt.projectservice.dto.ProjectResponseDto;
import ba.etf.nwt.projectservice.dto.ProjectUpdateDto;
import ba.etf.nwt.projectservice.entity.Project;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.repository.ProjectRepository;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserCacheService userCacheService;

    @InjectMocks
    private ProjectService projectService;

    private Project project;

    @BeforeEach
    void setUp() {
        project = new Project();
        project.setProjectId(1L);
        project.setName("Test Project");
        project.setClientId(10L);
        project.setOwnerUserId(5L);
        project.setBudget(5000.0);
        project.setDescription("Test description");
        project.setProgressPercent(0.0);
        project.setStatus("ACTIVE");
        project.setDeadline(new Date());
    }

    // ------------------------------------------------------------------ CREATE

    @Test
    void createProject_ShouldReturnDTO_WhenValidInput() {
        ProjectCreateDto dto = new ProjectCreateDto();
        dto.setName("Test Project");
        dto.setClientId(10L);
        dto.setOwnerUserId(5L);
        dto.setBudget(5000.0);
        dto.setDescription("Test description");

        when(projectRepository.save(any(Project.class))).thenReturn(project);

        ProjectResponseDto result = projectService.createProject(dto);

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("Test Project");
        assertThat(result.getStatus()).isEqualTo("ACTIVE");
        assertThat(result.getProgressPercent()).isEqualTo(0.0);

        verify(userCacheService).getOrFetchUser(5L);
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void createProject_ShouldSetStatusToActiveAndProgressToZero() {
        ProjectCreateDto dto = new ProjectCreateDto();
        dto.setName("New Project");
        dto.setClientId(10L);
        dto.setOwnerUserId(5L);
        dto.setBudget(1000.0);

        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> {
            Project saved = inv.getArgument(0);
            assertThat(saved.getStatus()).isEqualTo("ACTIVE");
            assertThat(saved.getProgressPercent()).isEqualTo(0.0);
            return project;
        });

        projectService.createProject(dto);

        verify(projectRepository).save(any(Project.class));
    }

    // ------------------------------------------------------------------ GET BY ID

    @Test
    void getProjectById_ShouldReturnDTO_WhenFound() {
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(userCacheService.getUserFullName(5L)).thenReturn("Test Owner");

        ProjectResponseDto result = projectService.getProjectById(1L);

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("Test Project");
        assertThat(result.getOwnerFullName()).isEqualTo("Test Owner");
    }

    @Test
    void getProjectById_ShouldThrowResourceNotFoundException_WhenNotFound() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.getProjectById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ------------------------------------------------------------------ GET ALL (PAGED)

    @Test
    void getAllProjects_ShouldReturnPage() {

        Page<Project> page = new PageImpl<>(
                List.of(project),
                PageRequest.of(0, 10),
                1
        );

        when(projectRepository.findAll(any(PageRequest.class))).thenReturn(page);
        when(userCacheService.getUserFullName(5L)).thenReturn("Test Owner");

        Page<ProjectResponseDto> result = projectService.getAllProjects(PageRequest.of(0, 10));

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getName()).isEqualTo("Test Project");

        verify(projectRepository).findAll(any(PageRequest.class));
    }

    @Test
    void getAllProjects_ShouldReturnEmptyPage_WhenNone() {

        Page<Project> page = new PageImpl<>(
                List.of(),
                PageRequest.of(0, 10),
                0
        );

        when(projectRepository.findAll(any(PageRequest.class))).thenReturn(page);

        Page<ProjectResponseDto> result = projectService.getAllProjects(PageRequest.of(0, 10));

        assertThat(result.getContent()).isEmpty();
    }

    // ------------------------------------------------------------------ GET BY CLIENT / OWNER

    @Test
    void getProjectsByClientId_ShouldReturnFilteredList() {
        when(projectRepository.findByClientId(10L)).thenReturn(List.of(project));
        when(userCacheService.getUserFullName(5L)).thenReturn("Test Owner");

        List<ProjectResponseDto> result = projectService.getProjectsByClientId(10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getClientId()).isEqualTo(10L);
    }

    @Test
    void getProjectsByOwnerUserId_ShouldReturnFilteredList() {
        when(projectRepository.findByOwnerUserId(5L)).thenReturn(List.of(project));
        when(userCacheService.getUserFullName(5L)).thenReturn("Test Owner");

        List<ProjectResponseDto> result = projectService.getProjectsByOwnerUserId(5L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getOwnerUserId()).isEqualTo(5L);
    }

    // ------------------------------------------------------------------ UPDATE

    @Test
    void updateProject_ShouldUpdateFields_WhenProvided() {
        ProjectUpdateDto dto = new ProjectUpdateDto();
        dto.setName("Updated Name");
        dto.setBudget(9000.0);
        dto.setStatus("COMPLETED");

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(projectRepository.save(any())).thenReturn(project);
        when(userCacheService.getUserFullName(5L)).thenReturn("Test Owner");

        ProjectResponseDto result = projectService.updateProject(1L, dto);

        assertThat(result).isNotNull();

        verify(projectRepository).save(argThat(p ->
                p.getName().equals("Updated Name") &&
                        p.getBudget().equals(9000.0) &&
                        p.getStatus().equals("COMPLETED")
        ));
    }

    @Test
    void updateProject_ShouldNotOverwriteFields_WhenDTOFieldsAreNull() {
        ProjectUpdateDto dto = new ProjectUpdateDto();

        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(projectRepository.save(any())).thenReturn(project);

        projectService.updateProject(1L, dto);

        verify(projectRepository).save(argThat(p ->
                p.getName().equals("Test Project") &&
                        p.getBudget().equals(5000.0)
        ));
    }

    @Test
    void updateProject_ShouldThrow_WhenProjectNotFound() {
        ProjectUpdateDto dto = new ProjectUpdateDto();
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.updateProject(99L, dto))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ------------------------------------------------------------------ DELETE

    @Test
    void deleteProject_ShouldCallDelete_WhenExists() {
        when(projectRepository.existsById(1L)).thenReturn(true);

        projectService.deleteProject(1L);

        verify(projectRepository).deleteById(1L);
    }

    @Test
    void deleteProject_ShouldThrow_WhenNotFound() {
        when(projectRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> projectService.deleteProject(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(projectRepository, never()).deleteById(any());
    }
}
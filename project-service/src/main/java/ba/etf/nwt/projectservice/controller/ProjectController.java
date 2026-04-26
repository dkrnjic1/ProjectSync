package ba.etf.nwt.projectservice.controller;

import ba.etf.nwt.projectservice.dto.ProjectCreateDto;
import ba.etf.nwt.projectservice.dto.ProjectResponseDto;
import ba.etf.nwt.projectservice.dto.ProjectUpdateDto;
import ba.etf.nwt.projectservice.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }


    @GetMapping
    public Page<ProjectResponseDto> getAllProjects(Pageable pageable) {
        return projectService.getAllProjects(pageable);
    }

    @GetMapping("/{id}")
    public ProjectResponseDto getProjectById(@PathVariable Long id) {
        return projectService.getProjectById(id);
    }

    @GetMapping("/client/{clientId}")
    public List<ProjectResponseDto> getProjectsByClientId(@PathVariable Long clientId) {
        return projectService.getProjectsByClientId(clientId);
    }

    @GetMapping("/owner/{ownerUserId}")
    public List<ProjectResponseDto> getProjectsByOwner(@PathVariable Long ownerUserId) {
        return projectService.getProjectsByOwnerUserId(ownerUserId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponseDto createProject(@Valid @RequestBody ProjectCreateDto dto) {
        return projectService.createProject(dto);
    }

    @PutMapping("/{id}")
    public ProjectResponseDto updateProject(@PathVariable Long id,
                                            @Valid @RequestBody ProjectUpdateDto dto) {
        return projectService.updateProject(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProject(@PathVariable Long id) {
        projectService.deleteProject(id);
    }

    @GetMapping("/active")
    public List<ProjectResponseDto> getActiveProjects() {
        return projectService.getActiveProjects();
    }

    @GetMapping("/completed")
    public List<ProjectResponseDto> getCompletedProjects() {
        return projectService.getCompletedProjects();
    }

    @GetMapping("/search")
    public List<ProjectResponseDto> searchProjects(@RequestParam String keyword) {
        return projectService.searchProjectsByName(keyword);
    }
}
package ba.etf.nwt.projectservice.service;

import ba.etf.nwt.projectservice.dto.ProjectCreateDto;
import ba.etf.nwt.projectservice.dto.ProjectResponseDto;
import ba.etf.nwt.projectservice.dto.ProjectUpdateDto;
import ba.etf.nwt.projectservice.entity.Project;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.repository.ProjectRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Transactional
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserCacheService userCacheService;

    public ProjectService(ProjectRepository projectRepository,
                          UserCacheService userCacheService) {
        this.projectRepository = projectRepository;
        this.userCacheService = userCacheService;
    }


    public Page<ProjectResponseDto> getAllProjects(Pageable pageable) {
        return projectRepository.findAll(pageable)
                .map(this::mapToResponse);
    }

    public ProjectResponseDto getProjectById(Long id) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project with id " + id + " not found"));

        return mapToResponse(project);
    }

    public List<ProjectResponseDto> getProjectsByClientId(Long clientId) {
        return projectRepository.findByClientId(clientId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<ProjectResponseDto> getProjectsByOwnerUserId(Long ownerUserId) {
        return projectRepository.findByOwnerUserId(ownerUserId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public ProjectResponseDto createProject(ProjectCreateDto dto) {

        userCacheService.getOrFetchUser(dto.getOwnerUserId());

        Project project = new Project();
        project.setName(dto.getName());
        project.setClientId(dto.getClientId());
        project.setOwnerUserId(dto.getOwnerUserId());
        project.setBudget(dto.getBudget());
        project.setDescription(dto.getDescription());
        project.setDeadline(dto.getDeadline());

        project.setProgressPercent(0.0);
        project.setStatus("ACTIVE");

        Project saved = projectRepository.save(project);

        return mapToResponse(saved);
    }

    public ProjectResponseDto updateProject(Long id, ProjectUpdateDto dto) {

        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project with id " + id + " not found"));

        if (dto.getName() != null) project.setName(dto.getName());
        if (dto.getClientId() != null) project.setClientId(dto.getClientId());

        if (dto.getOwnerUserId() != null) {
            userCacheService.getOrFetchUser(dto.getOwnerUserId());
            project.setOwnerUserId(dto.getOwnerUserId());
        }

        if (dto.getBudget() != null) project.setBudget(dto.getBudget());
        if (dto.getDescription() != null) project.setDescription(dto.getDescription());
        if (dto.getDeadline() != null) project.setDeadline(dto.getDeadline());
        if (dto.getProgressPercent() != null) project.setProgressPercent(dto.getProgressPercent());
        if (dto.getStatus() != null) project.setStatus(dto.getStatus());

        Project updated = projectRepository.save(project);

        return mapToResponse(updated);
    }

    public void deleteProject(Long id) {

        if (!projectRepository.existsById(id)) {
            throw new ResourceNotFoundException("Project with id " + id + " not found");
        }

        projectRepository.deleteById(id);
    }

    private ProjectResponseDto mapToResponse(Project project) {

        String ownerFullName = userCacheService.getUserFullNameSafe(project.getOwnerUserId());


        return new ProjectResponseDto(
                project.getProjectId(),
                project.getName(),
                project.getClientId(),
                project.getOwnerUserId(),
                ownerFullName,
                project.getBudget(),
                project.getDescription(),
                project.getDeadline(),
                project.getProgressPercent(),
                project.getStatus()
        );
    }

    public List<ProjectResponseDto> getActiveProjects() {
        return projectRepository.findAllActiveProjects()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<ProjectResponseDto> getCompletedProjects() {
        return projectRepository.findCompletedProjects()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<ProjectResponseDto> searchProjectsByName(String keyword) {
        return projectRepository.searchByName(keyword)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }
}
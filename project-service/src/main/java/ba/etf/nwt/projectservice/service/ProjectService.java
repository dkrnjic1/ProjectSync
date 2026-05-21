package ba.etf.nwt.projectservice.service;

import ba.etf.nwt.projectservice.dto.ProjectCreateDto;
import ba.etf.nwt.projectservice.dto.ProjectMemberDto;
import ba.etf.nwt.projectservice.dto.ProjectResponseDto;
import ba.etf.nwt.projectservice.dto.ProjectUpdateDto;
import ba.etf.nwt.projectservice.dto.event.ProjectStatusChangedEvent;
import ba.etf.nwt.projectservice.entity.Project;
import ba.etf.nwt.projectservice.exception.ResourceNotFoundException;
import ba.etf.nwt.projectservice.repository.ProjectRepository;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import ba.etf.nwt.projectservice.service.messaging.ProjectEventProducer;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository  projectRepository;
    private final UserCacheService   userCacheService;
    private final TaskRepository taskRepository;
    private final ProjectEventProducer projectEventProducer;

    // ═══════════════════════════════════════════════════════════════════════════
    // Existing methods — preserved exactly, no logic changes
    // ═══════════════════════════════════════════════════════════════════════════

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

    /**
     * Non-paginated — used by GET /owner/{ownerUserId} where the LEAD fetches
     * their own project list as a flat list (no pagination needed there).
     */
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

        return mapToResponse(projectRepository.save(project));
    }

    public ProjectResponseDto updateProject(Long id, ProjectUpdateDto dto) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project with id " + id + " not found"));

        if (dto.getName() != null)        project.setName(dto.getName());
        if (dto.getClientId() != null)    project.setClientId(dto.getClientId());

        if (dto.getOwnerUserId() != null) {
            userCacheService.getOrFetchUser(dto.getOwnerUserId());
            project.setOwnerUserId(dto.getOwnerUserId());
        }

        if (dto.getBudget() != null)          project.setBudget(dto.getBudget());
        if (dto.getDescription() != null)     project.setDescription(dto.getDescription());
        if (dto.getDeadline() != null)        project.setDeadline(dto.getDeadline());
        if (dto.getProgressPercent() != null) project.setProgressPercent(dto.getProgressPercent());
        String oldStatus = project.getStatus();
        boolean statusChanging = dto.getStatus() != null && !dto.getStatus().equals(oldStatus);
        if (dto.getStatus() != null)           project.setStatus(dto.getStatus());
        Project updated = projectRepository.save(project);
        // Publish event AFTER successful save so the event reflects committed state
        if (statusChanging) {
            projectEventProducer.publishProjectStatusChanged(
                    new ProjectStatusChangedEvent(
                            updated.getProjectId(),
                            updated.getName(),
                            oldStatus,
                            updated.getStatus(),
                            null // changedByUserId resolved from SecurityContext at call site
                    )
            );
        }
        return mapToResponse(updated);
    }

    public void deleteProject(Long id) {
        if (!projectRepository.existsById(id)) {
            throw new ResourceNotFoundException("Project with id " + id + " not found");
        }
        projectRepository.deleteById(id);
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

    // ═══════════════════════════════════════════════════════════════════════════
    // New methods — required by the scoped controller logic
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * GET / for LEAD — paginated, own projects only.
     * The controller calls this instead of getAllProjects() when the user is a LEAD.
     */
    public Page<ProjectResponseDto> getProjectsByOwnerUserId(Long ownerUserId, Pageable pageable) {
        return projectRepository.findByOwnerUserId(ownerUserId, pageable)
                .map(this::mapToResponse);
    }

    /**
     * GET / for DEVELOPER — paginated, only projects where they have an assigned task.
     */
    public Page<ProjectResponseDto> getProjectsForDeveloper(Long userId, Pageable pageable) {
        return projectRepository.findByAssignedDeveloper(userId, pageable)
                .map(this::mapToResponse);
    }

    // ── Scoped active ─────────────────────────────────────────────────────────

    /**
     * GET /active for LEAD.
     */
    public List<ProjectResponseDto> getActiveProjectsByOwner(Long ownerUserId) {
        return projectRepository.findActiveByOwnerUserId(ownerUserId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /active for DEVELOPER.
     */
    public List<ProjectResponseDto> getActiveProjectsForDeveloper(Long userId) {
        return projectRepository.findActiveByAssignedDeveloper(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // ── Scoped completed ──────────────────────────────────────────────────────

    /**
     * GET /completed for LEAD.
     */
    public List<ProjectResponseDto> getCompletedProjectsByOwner(Long ownerUserId) {
        return projectRepository.findCompletedByOwnerUserId(ownerUserId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /completed for DEVELOPER.
     */
    public List<ProjectResponseDto> getCompletedProjectsForDeveloper(Long userId) {
        return projectRepository.findCompletedByAssignedDeveloper(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // ── Scoped search ─────────────────────────────────────────────────────────

    /**
     * GET /search for LEAD — keyword filtered to own projects.
     */
    public List<ProjectResponseDto> searchProjectsByNameAndOwner(String keyword, Long ownerUserId) {
        return projectRepository.searchByNameAndOwner(keyword, ownerUserId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /search for DEVELOPER — keyword filtered to assigned projects.
     */
    public List<ProjectResponseDto> searchProjectsByNameForDeveloper(String keyword, Long userId) {
        return projectRepository.searchByNameForDeveloper(keyword, userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // ── Billing-service Feign endpoints (IDs only) ────────────────────────────

    /**
     * Called by GET /ids/owner/{ownerUserId} — used by billing-service Feign client.
     * Returns only IDs, keeping the payload minimal.
     */
    public List<Long> getProjectIdsByOwner(Long ownerUserId) {
        return projectRepository.findProjectIdsByOwnerUserId(ownerUserId);
    }

    /**
     * Called by GET /ids/developer/{userId} — used by billing-service Feign client.
     */
    public List<Long> getProjectIdsForDeveloper(Long userId) {
        return projectRepository.findProjectIdsByAssignedDeveloper(userId);
    }

    /**
     * Called by GET /ids/client/{clientId} — used by billing-service Feign client.
     */
    public List<Long> getProjectIdsByClient(Long clientId) {
        return projectRepository.findProjectIdsByClientId(clientId);
    }
    /**
     * Returns all member user IDs for a project.
     * Called by GET /api/projects/{projectId}/members (internal, permit-all).
     * Used by communication-service RabbitMQ consumers to resolve notification recipients.
     */
    public ProjectMemberDto getProjectMembers(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Project with id " + projectId + " not found"));

        List<Long> developerIds = taskRepository.findDistinctAssignedUserIdsByProjectId(projectId);

        return new ProjectMemberDto(
                project.getOwnerUserId(),
                project.getClientId(),
                developerIds
        );
    }
    //internal endpoint - used by the system for caching project in other services

    public ProjectResponseDto getProjectByIdInternal(Long id) {

        Project project = projectRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Project not found"));

        return mapToResponse(project);
    }


    // ═══════════════════════════════════════════════════════════════════════════
    // Private helpers
    // ═══════════════════════════════════════════════════════════════════════════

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
}
package ba.etf.nwt.projectservice.controller;

import ba.etf.nwt.projectservice.dto.ProjectCreateDto;
import ba.etf.nwt.projectservice.dto.ProjectMemberDto;
import ba.etf.nwt.projectservice.dto.ProjectResponseDto;
import ba.etf.nwt.projectservice.dto.ProjectUpdateDto;
import ba.etf.nwt.projectservice.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import ba.etf.nwt.projectservice.security.ProjectAuthorizationService;
import ba.etf.nwt.projectservice.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService             projectService;
    private final ProjectAuthorizationService authz;

    /**
     * GET /api/projects
     *
     * ADMIN      → all projects (paginated)
     * LEAD       → only projects they own
     * DEVELOPER  → only projects where they have at least one assigned task
     * CLIENT     → not allowed here — they use GET /client/{clientId}
     */
    @GetMapping
    public Page<ProjectResponseDto> getAllProjects(Pageable pageable) {
        if (SecurityUtils.isAdmin()) {
            return projectService.getAllProjects(pageable);
        }
        if (SecurityUtils.isLead()) {
            return projectService.getProjectsByOwnerUserId(SecurityUtils.currentUserId(), pageable);
        }
        if (SecurityUtils.isDeveloper()) {
            return projectService.getProjectsForDeveloper(SecurityUtils.currentUserId(), pageable);
        }
        // CLIENT has no paginated project list — direct them to /client/{clientId}
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN,
                "Clients should use GET /api/projects/client/{clientId}");
    }

    /**
     * GET /api/projects/{id}
     * Visibility check: ADMIN, owning LEAD, assigned DEVELOPER, project CLIENT.
     */
    @GetMapping("/{id}")
    public ProjectResponseDto getProjectById(@PathVariable Long id) {
        authz.assertCanReadProject(id);
        return projectService.getProjectById(id);
    }

    /**
     * GET /api/projects/client/{clientId}
     * ADMIN or the CLIENT whose id matches.
     */
    @GetMapping("/client/{clientId}")
    public List<ProjectResponseDto> getProjectsByClientId(@PathVariable Long clientId) {
        authz.assertCanListByClient(clientId);
        return projectService.getProjectsByClientId(clientId);
    }

    @GetMapping("/ids/owner/{ownerUserId}")
    public List<Long> getProjectIdsByOwner(@PathVariable Long ownerUserId) {
        authz.assertCanListByOwner(ownerUserId);
        return projectService.getProjectIdsByOwner(ownerUserId);
    }

    @GetMapping("/ids/client/{clientId}")
    public List<Long> getProjectIdsByClient(@PathVariable Long clientId) {
        authz.assertCanListByClient(clientId);
        return projectService.getProjectIdsByClient(clientId);
    }

    @GetMapping("/ids/developer/{userId}")
    public List<Long> getProjectIdsForDeveloper(@PathVariable Long userId) {
        if (
                !SecurityUtils.isAdmin()
                        && !(SecurityUtils.isDeveloper() && SecurityUtils.isCurrentUser(userId))
        ) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN,
                    "You do not have permission to list project ids for this developer"
            );
        }

        return projectService.getProjectIdsForDeveloper(userId);
    }

    /**
     * GET /api/projects/owner/{ownerUserId}
     * ADMIN or the LEAD themselves.
     */
    @GetMapping("/owner/{ownerUserId}")
    public List<ProjectResponseDto> getProjectsByOwner(@PathVariable Long ownerUserId) {
        authz.assertCanListByOwner(ownerUserId);
        return projectService.getProjectsByOwnerUserId(ownerUserId);
    }

    /**
     * POST /api/projects
     * ADMIN or LEAD — LEAD automatically becomes the owner.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponseDto createProject(@Valid @RequestBody ProjectCreateDto dto) {
        authz.assertCanCreateProject();
        // Inject the current user as owner so a LEAD cannot spoof a different ownerUserId
        dto.setOwnerUserId(SecurityUtils.currentUserId());
        return projectService.createProject(dto);
    }

    /**
     * PUT /api/projects/{id}
     * ADMIN or the LEAD who owns the project.
     */
    @PutMapping("/{id}")
    public ProjectResponseDto updateProject(
            @PathVariable Long id,
            @Valid @RequestBody ProjectUpdateDto dto) {
        authz.assertCanModifyProject(id);
        return projectService.updateProject(id, dto);
    }

    /**
     * DELETE /api/projects/{id}
     * ADMIN only.
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProject(@PathVariable Long id) {
        authz.assertCanDeleteProject();
        projectService.deleteProject(id);
    }

    /**
     * GET /api/projects/active
     * ADMIN → all active; LEAD → own active; DEVELOPER → active projects they are assigned to.
     * CLIENT is excluded — they see their project via /client/{clientId}.
     */
    @GetMapping("/active")
    public List<ProjectResponseDto> getActiveProjects() {
        if (SecurityUtils.isAdmin()) {
            return projectService.getActiveProjects();
        }
        if (SecurityUtils.isLead()) {
            return projectService.getActiveProjectsByOwner(SecurityUtils.currentUserId());
        }
        if (SecurityUtils.isDeveloper()) {
            return projectService.getActiveProjectsForDeveloper(SecurityUtils.currentUserId());
        }
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN);
    }

    /**
     * GET /api/projects/completed
     * Same visibility rules as /active.
     */
    @GetMapping("/completed")
    public List<ProjectResponseDto> getCompletedProjects() {
        if (SecurityUtils.isAdmin()) {
            return projectService.getCompletedProjects();
        }
        if (SecurityUtils.isLead()) {
            return projectService.getCompletedProjectsByOwner(SecurityUtils.currentUserId());
        }
        if (SecurityUtils.isDeveloper()) {
            return projectService.getCompletedProjectsForDeveloper(SecurityUtils.currentUserId());
        }
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN);
    }

    /**
     * GET /api/projects/search?keyword=
     * ADMIN → global search; LEAD → within own projects; DEVELOPER → within assigned projects.
     */
    @GetMapping("/search")
    public List<ProjectResponseDto> searchProjects(@RequestParam String keyword) {
        if (SecurityUtils.isAdmin()) {
            return projectService.searchProjectsByName(keyword);
        }
        if (SecurityUtils.isLead()) {
            return projectService.searchProjectsByNameAndOwner(keyword, SecurityUtils.currentUserId());
        }
        if (SecurityUtils.isDeveloper()) {
            return projectService.searchProjectsByNameForDeveloper(keyword, SecurityUtils.currentUserId());
        }
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN);
    }

    /**
     * GET /api/projects/{projectId}/members
     *
     * Returns ownerUserId, clientId, and all distinct developerIds for a project.
     * Called internally by communication-service RabbitMQ consumers to resolve
     * notification recipients. No user authentication context is available in
     * an async consumer, so this endpoint is permitAll in the security config.
     *
     * NOT intended for direct browser calls — it is an internal service endpoint.
     */
    @GetMapping("/{projectId}/members")
    public ProjectMemberDto getProjectMembers(@PathVariable Long projectId) {
        return projectService.getProjectMembers(projectId);
    }
    //internal endpoint for system, used for caching project in other microservices

    @GetMapping("/internal/projects/{id}")
    public ResponseEntity<ProjectResponseDto> getInternalProject(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(projectService.getProjectByIdInternal(id));
    }
}
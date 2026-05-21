package ba.etf.nwt.communicationservice.client;

import ba.etf.nwt.communicationservice.client.dto.ProjectDto;
import ba.etf.nwt.communicationservice.client.dto.ProjectMemberDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Feign client for the project-service (Eureka: "project-service").
 *
 * The project-service GET /api/projects/{id} already applies full role-based
 * visibility (LEAD: ownerUserId check, DEVELOPER: assigned task check).
 * If the current user has no access, the call returns 403, which
 * CommentAuthorizationService catches and re-throws as a local 403.
 *
 * FeignSecurityConfig in the communication service ensures X-User-Id,
 * X-User-Email, and X-User-Role are forwarded on every outbound Feign call.
 */
@FeignClient(name = "project-service", contextId = "projectClient", path = "/api/projects")
public interface ProjectServiceClient {

    /**
     * Fetches minimal project info. Used only to verify visibility —
     * the returned data itself is not used for business logic here.
     */
    @GetMapping("/{projectId}")
    ProjectDto getProjectById(@PathVariable("projectId") Long projectId);
    /**
     * IDs of all projects owned by a LEAD.
     * Used by CommentService.searchCommentsScoped() to scope keyword search.
     */
    @GetMapping("/ids/owner/{ownerUserId}")
    List<Long> getProjectIdsByOwner(@PathVariable("ownerUserId") Long ownerUserId);

    /**
     * IDs of all projects a DEVELOPER is assigned to (via tasks).
     * Used by CommentService.searchCommentsScoped() to scope keyword search.
     */
    @GetMapping("/ids/developer/{userId}")
    List<Long> getProjectIdsForDeveloper(@PathVariable("userId") Long userId);

    @GetMapping("/{projectId}/members")
    ProjectMemberDto getProjectMembers(@PathVariable("projectId") Long projectId);
}
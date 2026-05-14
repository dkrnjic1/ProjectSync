package ba.etf.nwt.communicationservice.service;
import ba.etf.nwt.communicationservice.client.ProjectServiceClient;
import ba.etf.nwt.communicationservice.client.dto.ProjectDto;
import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.repository.CommentRepository;
import ba.etf.nwt.communicationservice.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Centralises all security/ownership decisions for the Comment resource.
 *
 * Domain model:
 *   Comment.projectId          — which project the comment belongs to
 *   Comment.userCache.userId   — who wrote the comment
 *
 * Visibility rules:
 *   ADMIN     → all comments on all projects
 *   LEAD      → comments on projects they own (ownerUserId == currentUserId)
 *   DEVELOPER → comments on projects they are assigned to (via task membership)
 *   CLIENT    → forbidden — clients are not involved in internal project discussions
 *
 * Write rules:
 *   Create   → LEAD (on own projects) or DEVELOPER (on assigned projects)
 *   Update / Patch → only the author (comment.userCache.userId == currentUserId),
 *                    regardless of role — a LEAD cannot edit a DEVELOPER's comment
 *   Delete   → ADMIN only
 *
 * Project membership for DEVELOPER is verified via the project-service Feign call.
 * FeignSecurityConfig in the communication service ensures user headers are forwarded.
 */
@Service
@RequiredArgsConstructor
public class CommentAuthorizationService {

    private final CommentRepository    commentRepository;
    private final ProjectServiceClient projectClient;

    // ─── Read checks ──────────────────────────────────────────────────────────

    /**
     * GET / (all comments), GET /paginated, GET /counts-per-project.
     * ADMIN only for the global list — LEAD and DEVELOPER must use project-scoped endpoints.
     */
    public void assertCanReadAll() {
        if (SecurityUtils.isAdmin()) return;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Use GET /by-project/{projectId} to read comments for your projects");
    }

    /**
     * GET /{id} and GET /{id}/enriched — single comment read.
     * ADMIN, owning LEAD, or DEVELOPER assigned to the project.
     * CLIENT: forbidden.
     */
    public void assertCanReadComment(Long commentId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isClient()) throw forbidden();

        Comment comment = loadComment(commentId);
        assertProjectVisibility(comment.getProjectId());
    }

    /**
     * GET /by-project/{projectId} and GET /project/{projectId}/paginated
     * and GET /project/{projectId}/enriched and GET /search.
     * ADMIN, owning LEAD, or DEVELOPER assigned to the project.
     * CLIENT: forbidden.
     */
    public void assertCanReadByProject(Long projectId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isClient()) throw forbidden();
        assertProjectVisibility(projectId);
    }

    // ─── Write checks ─────────────────────────────────────────────────────────

    /**
     * POST / and POST /batch — create a comment.
     * LEAD on a project they own, or DEVELOPER assigned to the project.
     * The projectId comes from the Comment entity itself.
     * CLIENT: forbidden.
     */
    public void assertCanCreateComment(Long projectId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isClient()) throw forbidden();

        // Both LEAD and DEVELOPER are verified via project visibility:
        // - LEAD: project-service checks ownerUserId == currentUserId
        // - DEVELOPER: project-service checks assigned task membership
        // The Feign call throws 403 if neither condition holds.
        assertProjectVisibility(projectId);
    }

    /**
     * PUT /{id} and PATCH /{id} — only the original author may edit their comment.
     * Role does not matter here — a LEAD cannot edit a DEVELOPER's comment and vice versa.
     * ADMIN can edit any comment.
     */
    public void assertCanUpdateComment(Long commentId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isClient()) throw forbidden();

        Comment comment = loadComment(commentId);

        // Verify the caller can see the project first (role-based scope)
        assertProjectVisibility(comment.getProjectId());

        // Then enforce author-only edit rule
        Long authorId = comment.getUserCache().getUserId();
        if (!SecurityUtils.isCurrentUser(authorId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the comment author may edit this comment");
        }
    }

    /**
     * DELETE /{id} — ADMIN only.
     */
    public void assertCanDeleteComment() {
        if (SecurityUtils.isAdmin()) return;
        throw forbidden();
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    /**
     * Verifies the current user can see the given project.
     *
     * For LEAD:      project-service checks ownerUserId == currentUserId.
     * For DEVELOPER: project-service checks existsByProjectIdAndAssignedUserId.
     *
     * The Feign call forwards the current user's headers via FeignSecurityConfig,
     * so the project-service applies its own visibility rules automatically.
     * A 403 response from project-service is re-thrown here as a local 403.
     */
    private void assertProjectVisibility(Long projectId) {
        fetchProject(projectId); // throws 403 if not visible, 404 if not found
    }

    private Comment loadComment(Long commentId) {
        return commentRepository.findById(commentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Comment not found: " + commentId));
    }

    private ProjectDto fetchProject(Long projectId) {
        try {
            return projectClient.getProjectById(projectId);
        } catch (feign.FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Project not found: " + projectId);
        } catch (feign.FeignException.Forbidden e) {
            throw forbidden();
        } catch (feign.FeignException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not reach project-service");
        }
    }

    private ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN,
                "You do not have permission to perform this action");
    }
}

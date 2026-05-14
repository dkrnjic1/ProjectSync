package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.dto.CommentResponseDto;
import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.security.SecurityUtils;
import ba.etf.nwt.communicationservice.service.CommentAuthorizationService;
import ba.etf.nwt.communicationservice.service.CommentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService             service;
    private final CommentAuthorizationService authz;

    // ─── Read endpoints ───────────────────────────────────────────────────────

    /**
     * GET /api/comments
     * ADMIN only — global list across all projects.
     * LEAD and DEVELOPER must use GET /by-project/{projectId}.
     * CLIENT: forbidden.
     */
    @GetMapping
    public List<CommentResponseDto> getAll() {
        authz.assertCanReadAll();
        return service.getAllComments();
    }

    /**
     * GET /api/comments/{id}
     * ADMIN, owning LEAD, or DEVELOPER assigned to the comment's project.
     * CLIENT: forbidden.
     */
    @GetMapping("/{id}")
    public ResponseEntity<CommentResponseDto> getById(@PathVariable Long id) {
        authz.assertCanReadComment(id);
        try {
            return ResponseEntity.ok(service.getCommentById(id));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * GET /api/comments/by-project/{projectId}
     * ADMIN, owning LEAD, or DEVELOPER assigned to the project.
     * CLIENT: forbidden.
     */
    @GetMapping("/by-project/{projectId}")
    public ResponseEntity<List<CommentResponseDto>> getByProject(@PathVariable Long projectId) {
        authz.assertCanReadByProject(projectId);
        return ResponseEntity.ok(service.getCommentsByProjectId(projectId));
    }

    // ─── Create ───────────────────────────────────────────────────────────────

    /**
     * POST /api/comments
     * LEAD on a project they own, or DEVELOPER assigned to the project.
     * The comment entity must carry the correct projectId and userId
     * (userId is overridden from the security context to prevent spoofing).
     * CLIENT: forbidden.
     */
    @PostMapping
    public ResponseEntity<CommentResponseDto> create(@Valid @RequestBody Comment comment) {
        authz.assertCanCreateComment(comment.getProjectId());
        // Enforce that the comment is attributed to the current user —
        // a caller cannot post a comment as someone else.
        comment.getUserCache().setUserId(SecurityUtils.currentUserId());
        CommentResponseDto created = service.addComment(comment);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    // ─── Update ───────────────────────────────────────────────────────────────

    /**
     * PUT /api/comments/{id}
     * Only the original author (any role) may fully replace their comment.
     * ADMIN may edit any comment.
     * CLIENT: forbidden.
     */
    @PutMapping("/{id}")
    public ResponseEntity<CommentResponseDto> update(
            @PathVariable Long id,
            @Valid @RequestBody Comment comment) {
        authz.assertCanUpdateComment(id);
        try {
            return ResponseEntity.ok(service.updateComment(id, comment));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * PATCH /api/comments/{id}
     * Same author-only rule as PUT — partial update.
     * ADMIN may patch any comment.
     */
    @PatchMapping(value = "/{id}", consumes = {
            "application/json",
            "application/merge-patch+json"
    })
    public ResponseEntity<CommentResponseDto> patch(
            @PathVariable Long id,
            @RequestBody Map<String, Object> patch) {
        authz.assertCanUpdateComment(id);
        return ResponseEntity.ok(service.patchComment(id, patch));
    }

    // ─── Delete ───────────────────────────────────────────────────────────────

    /**
     * DELETE /api/comments/{id}
     * ADMIN only.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        authz.assertCanDeleteComment();
        try {
            service.deleteComment(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    // ─── Pagination ───────────────────────────────────────────────────────────

    /**
     * GET /api/comments/paginated
     * ADMIN only — global paginated list.
     */
    @GetMapping("/paginated")
    public ResponseEntity<Page<CommentResponseDto>> getPaginated(
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy) {
        authz.assertCanReadAll();
        return ResponseEntity.ok(service.getCommentsPaginated(page, size, sortBy));
    }

    /**
     * GET /api/comments/project/{projectId}/paginated
     * ADMIN, owning LEAD, or DEVELOPER assigned to the project.
     * CLIENT: forbidden.
     */
    @GetMapping("/project/{projectId}/paginated")
    public ResponseEntity<Page<CommentResponseDto>> getByProjectPaginated(
            @PathVariable Long projectId,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy) {
        authz.assertCanReadByProject(projectId);
        return ResponseEntity.ok(service.getCommentsByProjectPaginated(projectId, page, size, sortBy));
    }

    // ─── Batch ────────────────────────────────────────────────────────────────

    /**
     * POST /api/comments/batch
     * Same rules as single POST — all comments must belong to a project the
     * caller can post on. All projectIds in the batch are validated.
     * The userId on every comment is overridden to prevent spoofing.
     */
    @PostMapping("/batch")
    public ResponseEntity<List<CommentResponseDto>> createBatch(
            @RequestBody List<Comment> comments) {
        if (comments == null || comments.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        // Validate every distinct projectId in the batch
        comments.stream()
                .map(Comment::getProjectId)
                .distinct()
                .forEach(authz::assertCanCreateComment);
        // Stamp every comment with the current user's id
        comments.forEach(c -> c.getUserCache().setUserId(SecurityUtils.currentUserId()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.addCommentsBatch(comments));
    }

    // ─── Enriched views ───────────────────────────────────────────────────────

    /**
     * GET /api/comments/{id}/enriched
     * Same visibility rules as GET /{id}.
     */
    @GetMapping("/{id}/enriched")
    public ResponseEntity<CommentResponseDto> getEnriched(@PathVariable Long id) {
        authz.assertCanReadComment(id);
        return ResponseEntity.ok(service.getCommentWithUserInfo(id));
    }

    /**
     * GET /api/comments/project/{projectId}/enriched
     * Same visibility rules as GET /by-project/{projectId}.
     */
    @GetMapping("/project/{projectId}/enriched")
    public ResponseEntity<List<CommentResponseDto>> getByProjectEnriched(
            @PathVariable Long projectId) {
        authz.assertCanReadByProject(projectId);
        return ResponseEntity.ok(service.getCommentsByProjectWithUserInfo(projectId));
    }

    // ─── Search ───────────────────────────────────────────────────────────────

    /**
     * GET /api/comments/search?keyword=
     * ADMIN → global search across all projects.
     * LEAD  → search within own projects only.
     * DEVELOPER → search within assigned projects only.
     * CLIENT: forbidden.
     */
    @GetMapping("/search")
    public ResponseEntity<List<CommentResponseDto>> search(
            @RequestParam(required = false) String keyword) {
        if (SecurityUtils.isClient()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN);
        }
        if (SecurityUtils.isAdmin()) {
            return ResponseEntity.ok(service.searchComments(keyword));
        }
        // LEAD and DEVELOPER: scoped search filtered to accessible projects
        return ResponseEntity.ok(
                service.searchCommentsScoped(keyword, SecurityUtils.currentUserId(),
                        SecurityUtils.currentRole()));
    }

    // ─── Analytics ────────────────────────────────────────────────────────────

    /**
     * GET /api/comments/counts-per-project
     * ADMIN only — aggregate across all projects.
     */
    @GetMapping("/counts-per-project")
    public ResponseEntity<Map<Long, Long>> countsPerProject() {
        authz.assertCanReadAll();
        return ResponseEntity.ok(service.getCommentCountsPerProject());
    }
}
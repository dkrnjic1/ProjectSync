package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.dto.CommentResponseDto;
import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("/api/comments")
public class CommentController {

    private final CommentService service;

    public CommentController(CommentService service) {
        this.service = service;
    }

    @GetMapping
    public List<CommentResponseDto> getAll() {
        return service.getAllComments();
    }

    @GetMapping("/{id}")
    public ResponseEntity<CommentResponseDto> getById(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(service.getCommentById(id));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/by-user/{userId}")
    public ResponseEntity<List<CommentResponseDto>> getByAuthor(@PathVariable Long userId) {
        return ResponseEntity.ok(service.getCommentsByUser(userId));
    }

    @GetMapping("/by-project/{projectId}")
    public ResponseEntity<List<CommentResponseDto>> getByProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(service.getCommentsByProjectId(projectId));
    }

    @PostMapping
    public ResponseEntity<CommentResponseDto> create(@Valid @RequestBody Comment comment) {
        CommentResponseDto created = service.addComment(comment);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<CommentResponseDto> update(@PathVariable Long id, @Valid @RequestBody Comment comment) {
        try {
            return ResponseEntity.ok(service.updateComment(id, comment));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        try {
            service.deleteComment(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    // ── NON-TRIVIAL 1: Pagination & sorting ───────────────────────────────────
    // GET /api/comments/paginated?page=0&size=10&sortBy=id
    @GetMapping("/paginated")
    public ResponseEntity<Page<CommentResponseDto>> getPaginated(
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy) {
        return ResponseEntity.ok(service.getCommentsPaginated(page, size, sortBy));
    }

    // GET /api/comments/target/{targetId}/paginated?page=0&size=5&sortBy=id
    @GetMapping("/target/{targetId}/paginated")
    public ResponseEntity<Page<CommentResponseDto>> getByTargetPaginated(
            @PathVariable Long targetId,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy) {
        return ResponseEntity.ok(
                service.getCommentsByTargetPaginated(targetId, page, size, sortBy));
    }

    // ── NON-TRIVIAL 2: PATCH — JSON Merge Patch ───────────────────────────────
    // PATCH /api/comments/{id}
    // Body: { "content": "updated text" }   ← only changed fields are sent
    @PatchMapping(value = "/{id}", consumes = "application/merge-patch+json")
    public ResponseEntity<CommentResponseDto> patch(
            @PathVariable Long id,
            @RequestBody Map<String, Object> patch) {
        return ResponseEntity.ok(service.patchComment(id, patch));
    }

    // ── NON-TRIVIAL 3: Batch insert ───────────────────────────────────────────
    // POST /api/comments/batch
    @PostMapping("/batch")
    public ResponseEntity<List<CommentResponseDto>> createBatch(
            @Valid @RequestBody List<Comment> comments) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.addCommentsBatch(comments));
    }

    // ── NON-TRIVIAL 4: Entity graph — enriched with user info ────────────────
    // GET /api/comments/{id}/enriched
    /*@GetMapping("/{id}/enriched")
    public ResponseEntity<CommentResponseDto> getEnriched(@PathVariable Long id) {
        return ResponseEntity.ok(service.getCommentWithUserInfo(id));
    }

    // GET /api/comments/target/{targetId}/enriched
    @GetMapping("/target/{targetId}/enriched")
    public ResponseEntity<List<CommentResponseDto>> getByTargetEnriched(
            @PathVariable Long targetId) {
        return ResponseEntity.ok(service.getCommentsByTargetWithUserInfo(targetId));
    }*/

    // ── NON-TRIVIAL 5: Custom JPQL search ────────────────────────────────────
    // GET /api/comments/search?keyword=great
    // param is optional — pass none to get all comments
    @GetMapping("/search")
    public ResponseEntity<List<CommentResponseDto>> search(
            @RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(service.searchComments(keyword));
    }

    // GET /api/comments/counts-per-target
    @GetMapping("/counts-per-target")
    public ResponseEntity<Map<Long, Long>> countsPerProject() {
        return ResponseEntity.ok(service.getCommentCountsPerProject());
    }
}
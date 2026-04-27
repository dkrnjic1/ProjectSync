package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.dto.CommentResponseDto;
import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.repository.CommentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

//import ba.etf.nwt.communicationservice.scheduler.UserCacheScheduler;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;


import java.util.List;
@Transactional
@Service
public class CommentService {

    private final CommentRepository repository;
    private final UserCacheService userCacheService;

    public CommentService(CommentRepository repository,
                          UserCacheService userCacheService) {
        this.repository = repository;
        this.userCacheService = userCacheService;
    }

    public CommentResponseDto addComment(Comment comment) {

        // napuni cache odmah
        userCacheService.getOrFetchUser(comment.getUserId());

        Comment saved = repository.save(comment);
        return mapToResponse(saved);
    }

    public List<CommentResponseDto> getAllComments() {
        return repository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public CommentResponseDto getCommentById(Long id) {
        Comment comment = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Comment not found with id: " + id));

        return mapToResponse(comment);
    }

    public List<CommentResponseDto> getCommentsByUser(Long userId) {
        return repository.findByUserId(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<CommentResponseDto> getCommentsByProjectId(Long targetId) {
        return repository.findByProjectId(targetId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public CommentResponseDto updateComment(Long id, Comment updated) {
        Comment existing = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Comment not found with id: " + id));

        existing.setContent(updated.getContent());

        Comment saved = repository.save(existing);
        return mapToResponse(saved);
    }

    public void deleteComment(Long id) {
        if (!repository.existsById(id)) {
            throw new RuntimeException("Comment not found with id: " + id);
        }
        repository.deleteById(id);
    }

    private CommentResponseDto mapToResponse(Comment comment) {

        String fullName;

        try {
            fullName = userCacheService.getUserFullName(comment.getUserId());
        } catch (Exception e) {
            fullName = "Unknown User";
        }

        return new CommentResponseDto(
                comment.getCommentId(),
                comment.getProjectId(),
                comment.getUserId(),
                fullName,
                comment.getContent(),
                comment.getCreatedAt()
        );
    }

    // ── NON-TRIVIAL 1: Pagination & sorting ───────────────────────────────────
    // Accepts page, size and sortBy parameters — not auto-generated from a repo method.
    // The controller passes these through; the service builds the Pageable object
    // so the controller stays thin.

    public Page<CommentResponseDto> getCommentsPaginated(int page, int size, String sortBy) {
        Sort sort = Sort.by(Sort.Direction.DESC, sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        return repository.findAllPaginated(pageable)
                .map(c -> mapToResponse(c));
    }

    public Page<CommentResponseDto> getCommentsByTargetPaginated(Long projectId,
                                                                 int page, int size,
                                                                 String sortBy) {
        Sort sort = Sort.by(Sort.Direction.DESC, sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        return repository.findByProjectIdPaginated(projectId, pageable)
                .map(c -> mapToResponse(c));
    }

    // ── NON-TRIVIAL 2: PATCH — JSON Merge Patch (partial update) ─────────────
    // Only the fields present in the patch map are applied; absent keys leave
    // the existing values untouched. This is the merge-patch semantics described
    // in RFC 7396, without needing the full json-patch library.

    public CommentResponseDto patchComment(Long id, Map<String, Object> patch) {
        Comment comment = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Comment not found: " + id));

        if (patch.containsKey("content")) {
            String content = (String) patch.get("content");
            if (content == null || content.isBlank()) {
                throw new IllegalArgumentException("content must not be blank");
            }
            comment.setContent(content);
        }

        if (patch.containsKey("projectId")) {
            Object raw = patch.get("projectId");
            if (raw instanceof Number n) {
                comment.setProjectId(n.longValue());
            }
        }

        Comment updated = repository.save(comment);
        return mapToResponse(updated);
    }

    // ── NON-TRIVIAL 3: Batch insert with a single transaction ─────────────────
    // All comments are persisted inside one @Transactional boundary —
    // if any save fails the entire batch rolls back, giving all-or-nothing semantics.
    // This involves multiple repository calls that must succeed together.

    public List<CommentResponseDto> addCommentsBatch(List<Comment> comments) {
        if (comments == null || comments.isEmpty()) {
            throw new IllegalArgumentException("Batch must contain at least one comment");
        }

        List<CommentResponseDto> results = new ArrayList<>();

        for (Comment comment : comments) {
            if (comment.getContent() == null || comment.getContent().isBlank()) {
                // Throwing here triggers a rollback for all previously saved comments
                // in this transaction because @Transactional is on the class level.
                throw new IllegalArgumentException(
                        "All comments in batch must have non-blank content");
            }
            /*if (comment.getUserId() != null) {
                userCacheScheduler.cacheUserIfAbsent(comment.getAuthorUserId());
            }*/
            Comment saved = repository.save(comment);
            results.add(mapToResponse(saved));
        }

        return results;
    }

    // ── NON-TRIVIAL 4: Entity graph — enriched response with UserCache data ───
    // Uses the @EntityGraph declared on CommentRepository so JPA fetches
    // Comment + UserCache in a single JOIN query instead of two separate queries.

    /*public CommentResponseDto getCommentWithUserInfo(Long id) {
        Comment comment = repository.findByIdWithUserCache(id)
                .orElseThrow(() -> new RuntimeException("Comment not found: " + id));
        return mapToDto(comment, comment.getUserCache());
    }

    public List<CommentResponseDto> getCommentsByTargetWithUserInfo(Long targetId) {
        return repository.findByTargetIdWithUserCache(targetId).stream()
                .map(c -> mapToDto(c, c.getUserCache()))
                .toList();
    }*/

    // ── NON-TRIVIAL 5: Custom JPQL search (author + keyword) ─────────────────
    // Neither the author filter nor the keyword LIKE can be expressed together
    // as a single derived method name — they need the custom @Query in the repo.

    public List<CommentResponseDto> searchComments(String keyword) {
        return repository.searchComments(keyword).stream()
                .map(c -> mapToResponse(c))
                .toList();
    }

    public Map<Long, Long> getCommentCountsPerProject() {
        List<Object[]> raw = repository.countPerProject();
        Map<Long, Long> result = new java.util.LinkedHashMap<>();
        for (Object[] row : raw) {
            result.put((Long) row[0], (Long) row[1]);
        }
        return result;
    }

}
package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.client.ProjectServiceClient;
import ba.etf.nwt.communicationservice.config.RabbitMQConfig;
import ba.etf.nwt.communicationservice.dto.CommentResponseDto;
import ba.etf.nwt.communicationservice.dto.event.CommentCreatedEvent;
import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.exception.ResourceNotFoundException;
import ba.etf.nwt.communicationservice.repository.CommentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommentService {

    private final CommentRepository    repository;
    private final UserCacheService     userCacheService;
    private final ProjectServiceClient projectClient;
    private final RabbitTemplate rabbitTemplate;


    public CommentResponseDto addComment(Comment comment) {
        userCacheService.getOrFetchUser(comment.getUserCache().getUserId());
        Comment saved = repository.save(comment);
        // Publish event so CommentCreatedConsumer creates notifications async.
        // Fire-and-forget — publish failure must never roll back the comment save.
        try {
            String authorFullName = saved.getUserCache() != null
                    ? saved.getUserCache().getFullName() : "Someone";
            String preview = saved.getContent() != null && saved.getContent().length() > 80
                    ? saved.getContent().substring(0, 80) + "..."
                    : saved.getContent();
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.COMMENT_CREATED_KEY,
                    new CommentCreatedEvent(
                            saved.getCommentId(),
                            saved.getProjectId(),
                            saved.getUserCache().getUserId(),
                            authorFullName,
                            preview,
                            0
                    )
            );
        } catch (Exception e) {
            log.warn("Failed to publish CommentCreatedEvent for comment {}: {}",
                    saved.getCommentId(), e.getMessage());
        }

        return mapToDto(saved);
    }

    public List<CommentResponseDto> getAllComments() {
        return repository.findAll()
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    public CommentResponseDto getCommentById(Long id) {
        Comment comment = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Comment not found with id: " + id));
        return mapToDto(comment);
    }

    public List<CommentResponseDto> getCommentsByProjectId(Long projectId) {
        return repository.findByProjectId(projectId)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    public CommentResponseDto updateComment(Long id, Comment updated) {
        Comment existing = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Comment not found with id: " + id));
        existing.setContent(updated.getContent());
        return mapToDto(repository.save(existing));
    }

    public void deleteComment(Long id) {
        if (!repository.existsById(id)) {
            throw new RuntimeException("Comment not found with id: " + id);
        }
        repository.deleteById(id);
    }

    public Page<CommentResponseDto> getCommentsPaginated(int page, int size, String sortBy) {
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, sortBy));
        return repository.findAllPaginated(pageable)
                .map(this::mapToDto);
    }

    public Page<CommentResponseDto> getCommentsByProjectPaginated(
            Long projectId, int page, int size, String sortBy) {
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, sortBy));
        return repository.findByProjectIdPaginated(projectId, pageable)
                .map(this::mapToDto);
    }

    public CommentResponseDto patchComment(Long id, Map<String, Object> patch) {
        Comment comment = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Comment not found: " + id));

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

        return mapToDto(repository.save(comment));
    }

    @Transactional
    public List<CommentResponseDto> addCommentsBatch(List<Comment> comments) {
        if (comments == null || comments.isEmpty()) {
            throw new IllegalArgumentException("Batch must contain at least one comment");
        }

        List<CommentResponseDto> results = new ArrayList<>();

        for (Comment comment : comments) {
            if (comment.getContent() == null || comment.getContent().isBlank()) {
                throw new IllegalArgumentException(
                        "All comments in batch must have non-blank content");
            }
            Comment saved = repository.save(comment);
            results.add(mapToDto(saved));
        }

        return results;
    }

    public CommentResponseDto getCommentWithUserInfo(Long id) {
        Comment comment = repository.findByIdWithUserCache(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Comment not found: " + id));
        return mapToDto(comment);
    }

    public List<CommentResponseDto> getCommentsByProjectWithUserInfo(Long projectId) {
        return repository.findByProjectIdWithUserCache(projectId)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    /**
     * Global keyword search — ADMIN only.
     */
    public List<CommentResponseDto> searchComments(String keyword) {
        return repository.searchComments(keyword)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    public Map<Long, Long> getCommentCountsPerProject() {
        List<Object[]> raw = repository.countPerProject();
        Map<Long, Long> result = new LinkedHashMap<>();
        for (Object[] row : raw) {
            result.put((Long) row[0], (Long) row[1]);
        }
        return result;
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // New scoped methods — required by the authorized controller
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * GET /search for LEAD and DEVELOPER — keyword search restricted to the
     * projects they can access.
     *
     * Resolution strategy:
     *   LEAD      → calls project-service GET /ids/owner/{userId}
     *   DEVELOPER → calls project-service GET /ids/developer/{userId}
     *
     * The Feign calls forward the current user's headers (FeignSecurityConfig),
     * so project-service applies its own scoping — we just use the returned IDs.
     *
     * @param keyword  search term (nullable — returns all scoped comments if null)
     * @param userId   the current user's id
     * @param role     the current user's role string ("LEAD" or "DEVELOPER")
     */
    public List<CommentResponseDto> searchCommentsScoped(
            String keyword, Long userId, String role) {

        List<Long> projectIds = resolveProjectIds(userId, role);

        if (projectIds.isEmpty()) return List.of();

        return repository.searchCommentsByProjectIds(projectIds, keyword)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // Private helpers
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Resolves the list of projectIds accessible to the current user via Feign.
     * Used for scoped search.
     */
    private List<Long> resolveProjectIds(Long userId, String role) {
        return switch (role) {
            case "LEAD"      -> projectClient.getProjectIdsByOwner(userId);
            case "DEVELOPER" -> projectClient.getProjectIdsForDeveloper(userId);
            default          -> List.of();
        };
    }

    private CommentResponseDto mapToDto(Comment comment) {
        UserCache userCache = comment.getUserCache();
        String email    = userCache != null ? userCache.getEmail()    : null;
        String fullName = userCache != null ? userCache.getFullName() : null;

        return new CommentResponseDto(
                comment.getCommentId(),
                comment.getProjectId(),
                comment.getContent(),
                comment.getCreatedAt(),
                email,
                fullName
        );
    }
}
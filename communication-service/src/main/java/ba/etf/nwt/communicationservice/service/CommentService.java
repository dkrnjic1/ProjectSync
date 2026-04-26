package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.dto.CommentResponseDto;
import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.repository.CommentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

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

    public Page<CommentResponseDto> getCommentsPaginated(Pageable pageable) {
        return repository.findAll(pageable)
                .map(this::mapToResponse);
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
}